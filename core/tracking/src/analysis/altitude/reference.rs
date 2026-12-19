use super::thresholds::{
    GPS_ELEVATION_THRESHOLD_M, OFFSET_WINDOW_MS, TERRAIN_ELEVATION_THRESHOLD_M,
};
use crate::model::Point;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Source {
    Terrain,
    Gps,
}

impl Source {
    pub fn threshold_m(self) -> f64 {
        match self {
            Source::Terrain => TERRAIN_ELEVATION_THRESHOLD_M,
            Source::Gps => GPS_ELEVATION_THRESHOLD_M,
        }
    }
}

#[derive(Clone, Copy, Debug)]
pub struct Sample {
    pub ele_m: f64,
    pub source: Source,
}

pub fn altitudes(segment: &[Point]) -> Vec<Sample> {
    if segment.iter().all(|p| p.terrain_ele_m.is_none()) {
        return segment
            .iter()
            .filter_map(|p| p.gps_ele_m)
            .map(|ele_m| Sample {
                ele_m,
                source: Source::Gps,
            })
            .collect();
    }
    let mut samples = Vec::with_capacity(segment.len());
    let mut i = 0;
    while i < segment.len() {
        if let Some(ele_m) = segment[i].terrain_ele_m {
            samples.push(Sample {
                ele_m,
                source: Source::Terrain,
            });
            i += 1;
            continue;
        }
        let end = segment[i..]
            .iter()
            .position(|p| p.terrain_ele_m.is_some())
            .map_or(segment.len(), |n| i + n);
        let gap = &segment[i..end];
        let offset = offset(segment[..i].iter().rev(), gap[0].time_ms)
            .or_else(|| offset(segment[end..].iter(), gap[gap.len() - 1].time_ms));
        if let Some(offset) = offset {
            samples.extend(gap.iter().filter_map(|p| p.gps_ele_m).map(|gps| Sample {
                ele_m: gps + offset,
                source: Source::Gps,
            }));
        }
        i = end;
    }
    samples
}

fn offset<'a>(points: impl Iterator<Item = &'a Point>, from_ms: i64) -> Option<f64> {
    let mut differences: Vec<f64> = points
        .take_while(|p| (p.time_ms - from_ms).abs() <= OFFSET_WINDOW_MS)
        .filter_map(|p| Some(p.terrain_ele_m? - p.gps_ele_m?))
        .collect();
    if differences.is_empty() {
        return None;
    }
    differences.sort_by(f64::total_cmp);
    Some(differences[differences.len() / 2])
}

#[cfg(test)]
mod tests {
    use super::*;

    const MINUTE_MS: i64 = 60_000;

    fn point(time_ms: i64, gps: Option<f64>, terrain: Option<f64>) -> Point {
        Point {
            time_ms,
            lat: 45.5,
            lon: 7.3,
            accuracy_m: Some(5.0),
            gps_ele_m: gps,
            speed_mps: None,
            terrain_ele_m: terrain,
        }
    }

    fn climb(inside: impl Fn(i64) -> bool) -> Vec<Point> {
        (0..30)
            .map(|i| {
                let height = 1000.0 + i as f64;
                point(i * 2000, Some(height - 47.0), inside(i).then_some(height))
            })
            .collect()
    }

    fn heights(samples: &[Sample]) -> Vec<f64> {
        samples.iter().map(|s| s.ele_m).collect()
    }

    fn expected() -> Vec<f64> {
        (0..30).map(|i| 1000.0 + i as f64).collect()
    }

    #[test]
    fn a_gap_in_the_middle_follows_the_terrain_without_steps() {
        let samples = altitudes(&climb(|i| !(10..20).contains(&i)));
        assert_eq!(heights(&samples), expected());
        assert_eq!(samples[5].source, Source::Terrain);
        assert_eq!(samples[15].source, Source::Gps);
    }

    #[test]
    fn a_gap_at_the_start_is_anchored_to_the_terrain_after_it() {
        let samples = altitudes(&climb(|i| i >= 10));
        assert_eq!(heights(&samples), expected());
    }

    #[test]
    fn without_terrain_the_gps_is_used_as_it_is() {
        let samples = altitudes(&climb(|_| false));
        let gps: Vec<f64> = expected().iter().map(|h| h - 47.0).collect();
        assert_eq!(heights(&samples), gps);
        assert!(samples.iter().all(|s| s.source == Source::Gps));
    }

    #[test]
    fn only_the_last_twenty_minutes_count_for_the_offset() {
        let mut points: Vec<Point> = (0..5)
            .map(|i| point(i * 2000, Some(953.0), Some(1000.0)))
            .collect();
        points.extend((0..5).map(|i| point(40 * MINUTE_MS + i * 2000, Some(960.0), Some(1000.0))));
        points.push(point(41 * MINUTE_MS, Some(960.0), None));
        let samples = altitudes(&points);
        assert_eq!(samples.last().unwrap().ele_m, 1000.0);
    }
}
