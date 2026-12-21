use std::collections::BTreeMap;

use stonemark_geo::haversine_m;

use super::thresholds::{
    DRIVING_MIN_MINUTES, DRIVING_SPEED_MPS, MAX_ACCURACY_M, WALKING_MAX_MPS,
    WALKING_MIN_DISPLACEMENT_M, WALKING_MIN_MINUTES, WALKING_MINUTE_M, WALKING_WINDOW_MINUTES,
};
use crate::model::{Pause, Point};

const MINUTE_MS: i64 = 60_000;

const MIN_MINUTE_SPAN_MS: i64 = 30_000;

#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Alerts {
    pub driving_since_ms: Option<i64>,
    pub walking_in_pause_since_ms: Option<i64>,
    pub driving_in_pause_since_ms: Option<i64>,
}

pub fn alerts(points: &[Point], pauses: &[Pause]) -> Alerts {
    let usable: Vec<&Point> = points
        .iter()
        .filter(|p| p.accuracy_m.is_none_or(|a| a <= MAX_ACCURACY_M))
        .collect();
    match pauses.iter().find(|pause| pause.end_ms.is_none()) {
        Some(open) => {
            let in_pause: Vec<&Point> = usable
                .iter()
                .copied()
                .filter(|p| p.time_ms >= open.start_ms)
                .collect();
            let minutes = minutes(&in_pause);
            Alerts {
                walking_in_pause_since_ms: walking_since(&minutes),
                driving_in_pause_since_ms: driving_since(&minutes),
                ..Alerts::default()
            }
        }
        None => {
            let from = pauses
                .iter()
                .filter_map(|pause| pause.end_ms)
                .max()
                .unwrap_or(i64::MIN);
            let recording: Vec<&Point> = usable
                .iter()
                .copied()
                .filter(|p| p.time_ms >= from)
                .collect();
            Alerts {
                driving_since_ms: driving_since(&minutes(&recording)),
                ..Alerts::default()
            }
        }
    }
}

struct Minute {
    start_ms: i64,
    end_ms: i64,
    path_m: f64,
    first: (f64, f64),
    last: (f64, f64),
}

impl Minute {
    fn speed_mps(&self) -> Option<f64> {
        let span = self.end_ms - self.start_ms;
        (span >= MIN_MINUTE_SPAN_MS).then(|| self.path_m / (span as f64 / 1000.0))
    }

    fn net_m(&self) -> f64 {
        haversine_m(self.first.0, self.first.1, self.last.0, self.last.1)
    }

    fn driving(&self) -> bool {
        self.speed_mps()
            .is_some_and(|speed| speed >= DRIVING_SPEED_MPS)
    }

    fn walking(&self) -> bool {
        self.net_m() >= WALKING_MINUTE_M
            && self
                .speed_mps()
                .is_some_and(|speed| speed <= WALKING_MAX_MPS)
    }
}

fn minutes(points: &[&Point]) -> Vec<Option<Minute>> {
    let Some(last) = points.last() else {
        return Vec::new();
    };
    let mut buckets: BTreeMap<i64, Vec<&Point>> = BTreeMap::new();
    for point in points {
        buckets
            .entry((last.time_ms - point.time_ms) / MINUTE_MS)
            .or_default()
            .push(point);
    }
    let oldest = *buckets.keys().next_back().unwrap_or(&0);
    (0..=oldest)
        .rev()
        .map(|k| {
            let bucket = buckets.get(&k)?;
            let (first, end) = (bucket.first()?, bucket.last()?);
            let path_m = bucket
                .windows(2)
                .map(|pair| haversine_m(pair[0].lat, pair[0].lon, pair[1].lat, pair[1].lon))
                .sum();
            Some(Minute {
                start_ms: first.time_ms,
                end_ms: end.time_ms,
                path_m,
                first: (first.lat, first.lon),
                last: (end.lat, end.lon),
            })
        })
        .collect()
}

fn driving_since(minutes: &[Option<Minute>]) -> Option<i64> {
    let fast = minutes
        .iter()
        .rev()
        .take_while(|minute| minute.as_ref().is_some_and(Minute::driving))
        .count();
    (fast >= DRIVING_MIN_MINUTES)
        .then(|| minutes[minutes.len() - fast].as_ref().map(|m| m.start_ms))
        .flatten()
}

fn walking_since(minutes: &[Option<Minute>]) -> Option<i64> {
    if minutes.len() < WALKING_WINDOW_MINUTES {
        return None;
    }
    let window = &minutes[minutes.len() - WALKING_WINDOW_MINUTES..];
    let walking = window.iter().flatten().filter(|m| m.walking()).count();
    let (first, last) = (
        window.iter().flatten().next()?,
        window.iter().flatten().next_back()?,
    );
    let displacement = haversine_m(first.first.0, first.first.1, last.last.0, last.last.1);
    if walking < WALKING_MIN_MINUTES || displacement < WALKING_MIN_DISPLACEMENT_M {
        return None;
    }
    let mut since = None;
    let mut still = 0;
    for minute in minutes.iter().rev() {
        match minute {
            Some(m) if m.walking() => {
                since = Some(m.start_ms);
                still = 0;
            }
            _ => {
                still += 1;
                if still > 1 {
                    break;
                }
            }
        }
    }
    since
}

#[cfg(test)]
mod tests {
    use super::*;

    const METERS_PER_DEGREE: f64 = 111_195.0;

    fn go(points: &mut Vec<Point>, seconds: i64, every_s: i64, speed_mps: f64) {
        let (mut time_ms, mut north_m) = points.last().map_or((0, 0.0), |p| {
            (p.time_ms, (p.lat - 45.5) * METERS_PER_DEGREE)
        });
        for _ in 0..seconds / every_s {
            time_ms += every_s * 1000;
            north_m += speed_mps * every_s as f64;
            points.push(Point {
                time_ms,
                lat: 45.5 + north_m / METERS_PER_DEGREE,
                lon: 7.3,
                accuracy_m: Some(5.0),
                gps_ele_m: None,
                speed_mps: None,
                terrain_ele_m: None,
            });
        }
    }

    fn stay(points: &mut Vec<Point>, seconds: i64, every_s: i64) {
        for i in 0..seconds / every_s {
            go(
                points,
                every_s,
                every_s,
                if i % 2 == 0 { 0.6 } else { -0.6 },
            );
        }
    }

    #[test]
    fn a_drive_after_a_walk_is_found_where_it_starts() {
        let mut points = Vec::new();
        go(&mut points, 600, 2, 1.0);
        let drive_start = points.last().unwrap().time_ms;
        go(&mut points, 360, 2, 15.0);
        let since = alerts(&points, &[]).driving_since_ms.unwrap();
        assert!(
            (since - drive_start).abs() <= 60_000,
            "{since} invece di circa {drive_start}"
        );
    }

    #[test]
    fn four_fast_minutes_are_not_a_drive() {
        let mut points = Vec::new();
        go(&mut points, 600, 2, 1.0);
        go(&mut points, 240, 2, 15.0);
        assert_eq!(alerts(&points, &[]).driving_since_ms, None);
    }

    #[test]
    fn walking_during_a_pause_is_noticed_and_standing_is_not() {
        let mut points = Vec::new();
        go(&mut points, 420, 10, 1.0);
        let pause = Pause {
            start_ms: points.last().unwrap().time_ms,
            end_ms: None,
        };
        stay(&mut points, 1200, 10);
        assert_eq!(alerts(&points, &[pause]).walking_in_pause_since_ms, None);

        let walk_start = points.last().unwrap().time_ms;
        go(&mut points, 360, 10, 1.0);
        let alerts = alerts(&points, &[pause]);
        let since = alerts.walking_in_pause_since_ms.unwrap();
        assert!(
            (since - walk_start).abs() <= 60_000,
            "{since} invece di circa {walk_start}"
        );
        assert_eq!(alerts.driving_since_ms, None);
    }

    #[test]
    fn driving_during_a_pause_is_not_walking() {
        let mut points = Vec::new();
        go(&mut points, 300, 2, 1.0);
        let pause = Pause {
            start_ms: points.last().unwrap().time_ms,
            end_ms: None,
        };
        go(&mut points, 420, 10, 15.0);
        let alerts = alerts(&points, &[pause]);
        assert_eq!(alerts.walking_in_pause_since_ms, None);
        assert!(alerts.driving_in_pause_since_ms.is_some(), "{alerts:?}");
    }
}
