mod alerts;
mod altitude;
mod clean;
mod distance;
mod elevation;
mod insights;
mod moving;
mod smooth;
mod thresholds;

pub use alerts::{Alerts, alerts};
pub use altitude::Source as ElevationSource;
pub use clean::clean;
pub use insights::{Highest, Insights, Split};

use crate::model::{Activity, Pause, Point, Pressure};
use altitude::Sample;
use distance::Step;
use elevation::Elevation;

const MAX_PROFILE_POINTS: usize = 300;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Stats {
    pub distance_m: f64,
    pub total_ms: i64,
    pub moving_ms: i64,
    pub gain_m: f64,
    pub loss_m: f64,
    pub max_ele_m: Option<f64>,
    pub min_ele_m: Option<f64>,
    pub current_ele_m: Option<f64>,
    pub current_source: Option<ElevationSource>,
    pub stopped_since_ms: Option<i64>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct ProfilePoint {
    pub distance_m: f64,
    pub ele_m: f64,
    pub time_ms: i64,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct TrackPoint {
    pub lat: f64,
    pub lon: f64,
    pub time_ms: i64,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Analysis {
    pub stats: Stats,
    pub track: Vec<Vec<TrackPoint>>,
    pub profile: Vec<ProfilePoint>,
    pub insights: Insights,
}

pub fn analyze(
    activity: &Activity,
    points: &[Point],
    pauses: &[Pause],
    pressure: &[Pressure],
) -> Analysis {
    let segments = clean(points, pauses);
    let mut distance_m = 0.0;
    let mut moving_ms = 0;
    let mut climb = Elevation::empty();
    let mut current: Option<Sample> = None;
    let mut track = Vec::with_capacity(segments.len());
    let mut profile = Vec::new();
    let mut parts = Vec::with_capacity(segments.len());
    let mut last_moving_ms: Option<i64> = None;
    for segment in &segments {
        let smoothed = smooth::smooth(segment);
        let steps = distance::steps(&smoothed);
        track.push(
            smoothed
                .first()
                .into_iter()
                .chain(steps.iter().map(|step| &smoothed[step.to_index]))
                .map(|p| TrackPoint {
                    lat: p.lat,
                    lon: p.lon,
                    time_ms: p.time_ms,
                })
                .collect(),
        );
        let heights = elevation::smoothed(&altitude::altitudes(segment, pressure));
        climb.add(elevation::from_samples(&heights));
        let segment_profile = profile_of(&steps, &heights, distance_m);
        profile.extend(segment_profile.iter().copied());
        current = heights.last().copied().or(current);
        distance_m += steps.iter().map(|step| step.meters).sum::<f64>();
        moving_ms += moving::moving_ms(&steps);
        if let Some(step) = steps.iter().rev().find(|step| moving::is_moving(step)) {
            last_moving_ms = Some(step.to_ms);
        }
        parts.push(insights::Segment {
            steps,
            heights,
            profile: segment_profile,
        });
    }
    let insights = insights::insights(
        &parts,
        activity,
        pauses,
        distance_m,
        climb.gain_m,
        climb.loss_m,
    );
    let end_ms = activity
        .ended_ms
        .or_else(|| points.last().map(|p| p.time_ms))
        .unwrap_or(activity.started_ms);
    let stopped_since_ms = segments.last().and_then(|segment| {
        let last_seen = segment.last()?.time_ms;
        let since = last_moving_ms.unwrap_or(segments[0].first()?.time_ms);
        (last_seen - since >= thresholds::STOPPED_AFTER_MS).then_some(since)
    });
    Analysis {
        stats: Stats {
            distance_m,
            total_ms: (end_ms - activity.started_ms).max(0),
            moving_ms,
            gain_m: climb.gain_m,
            loss_m: climb.loss_m,
            max_ele_m: climb.max_m,
            min_ele_m: climb.min_m,
            current_ele_m: current.map(|s| s.ele_m),
            current_source: current.map(|s| s.source),
            stopped_since_ms,
        },
        track,
        profile: thin(profile),
        insights,
    }
}

pub fn elevated_segments(
    points: &[Point],
    pauses: &[Pause],
    pressure: &[Pressure],
) -> Vec<Vec<(Point, Option<f64>)>> {
    clean(points, pauses)
        .into_iter()
        .map(|segment| {
            let heights = elevation::smoothed(&altitude::altitudes(&segment, pressure));
            let mut next = 0;
            segment
                .into_iter()
                .map(|point| {
                    while next < heights.len() && heights[next].time_ms < point.time_ms {
                        next += 1;
                    }
                    let ele = heights
                        .get(next)
                        .filter(|h| h.time_ms == point.time_ms)
                        .map(|h| h.ele_m);
                    (point, ele)
                })
                .collect()
        })
        .collect()
}

fn profile_of(steps: &[Step], heights: &[Sample], start_m: f64) -> Vec<ProfilePoint> {
    let mut points = Vec::with_capacity(heights.len());
    let mut walked_m = start_m;
    let mut next = 0;
    for height in heights {
        while next < steps.len() && steps[next].to_ms <= height.time_ms {
            walked_m += steps[next].meters;
            next += 1;
        }
        let within_m = steps
            .get(next)
            .filter(|step| step.from_ms < height.time_ms)
            .map_or(0.0, |step| {
                step.meters * (height.time_ms - step.from_ms) as f64
                    / (step.to_ms - step.from_ms) as f64
            });
        points.push(ProfilePoint {
            distance_m: walked_m + within_m,
            ele_m: height.ele_m,
            time_ms: height.time_ms,
        });
    }
    points
}

fn thin(profile: Vec<ProfilePoint>) -> Vec<ProfilePoint> {
    if profile.len() <= MAX_PROFILE_POINTS {
        return profile;
    }
    let stride = profile.len().div_ceil(MAX_PROFILE_POINTS - 1);
    let last = profile[profile.len() - 1];
    let mut thinned: Vec<ProfilePoint> = profile.into_iter().step_by(stride).collect();
    if thinned.last() != Some(&last) {
        thinned.push(last);
    }
    thinned
}

#[cfg(test)]
mod tests {
    use super::altitude::pressure_at;
    use super::*;

    const METERS_PER_DEGREE: f64 = 111_195.0;

    struct Walk {
        points: Vec<Point>,
        pressure: Vec<Pressure>,
        time_ms: i64,
        north_m: f64,
        ele_m: f64,
        gps_offset_m: f64,
        terrain: bool,
        barometer: bool,
        weather_hpa: f64,
        drift_hpa_per_h: f64,
    }

    impl Walk {
        fn new() -> Walk {
            Walk {
                points: Vec::new(),
                pressure: Vec::new(),
                time_ms: 0,
                north_m: 0.0,
                ele_m: 1000.0,
                gps_offset_m: 0.0,
                terrain: false,
                barometer: false,
                weather_hpa: 0.0,
                drift_hpa_per_h: 0.0,
            }
        }

        fn go(&mut self, seconds: i64, speed_mps: f64, climb_mps: f64) {
            for _ in 0..seconds {
                self.north_m += speed_mps;
                self.ele_m += climb_mps;
                self.push(0.0, 5.0);
            }
        }

        fn stay(&mut self, seconds: i64) {
            for i in 0..seconds {
                self.push(4.0 * (i as f64 * 1.7).sin(), 5.0);
            }
        }

        fn push(&mut self, jitter_m: f64, accuracy_m: f64) {
            self.time_ms += 1000;
            let i = self.points.len() as f64;
            self.points.push(Point {
                time_ms: self.time_ms,
                lat: 45.5 + (self.north_m + jitter_m) / METERS_PER_DEGREE,
                lon: 7.3 + jitter_m * 0.7 / METERS_PER_DEGREE,
                accuracy_m: Some(accuracy_m),
                gps_ele_m: Some(self.ele_m + self.gps_offset_m + 3.0 * (i * 0.9).sin()),
                speed_mps: None,
                terrain_ele_m: self.terrain.then(|| self.ele_m + (i * 1.3).sin()),
            });
            if self.barometer && self.time_ms % 5000 == 0 {
                let hours = self.time_ms as f64 / 3_600_000.0;
                self.pressure.push(Pressure {
                    time_ms: self.time_ms,
                    // 0,03 hPa di rumore: circa 25 cm
                    hpa: pressure_at(self.ele_m)
                        + self.weather_hpa
                        + self.drift_hpa_per_h * hours
                        + 0.03 * (i * 2.3).sin(),
                });
            }
        }

        fn analysis(&self, pauses: &[Pause]) -> Analysis {
            let activity = Activity {
                id: 1,
                started_ms: 0,
                ended_ms: Some(self.time_ms),
                name: None,
            };
            analyze(&activity, &self.points, pauses, &self.pressure)
        }

        fn stats(&self, pauses: &[Pause]) -> Stats {
            self.analysis(pauses).stats
        }
    }

    fn close(value: f64, expected: f64, tolerance: f64) -> bool {
        (value - expected).abs() <= expected * tolerance
    }

    #[test]
    fn a_straight_walk() {
        let mut walk = Walk::new();
        walk.go(1000, 1.0, 0.0);
        let stats = walk.stats(&[]);
        assert!(close(stats.distance_m, 1000.0, 0.01), "{stats:?}");
        assert!(
            close(stats.moving_ms as f64, 1_000_000.0, 0.01),
            "{stats:?}"
        );
    }

    #[test]
    fn a_long_stop_adds_neither_distance_nor_moving_time() {
        let mut walk = Walk::new();
        walk.go(600, 1.2, 0.0);
        walk.stay(1800);
        walk.go(600, 1.2, 0.0);
        let stats = walk.stats(&[]);
        assert!(close(stats.distance_m, 1440.0, 0.02), "{stats:?}");
        assert!(
            close(stats.moving_ms as f64, 1_200_000.0, 0.03),
            "{stats:?}"
        );
        assert_eq!(stats.total_ms, 3_000_000);
    }

    #[test]
    fn a_jump_and_an_inaccurate_point_are_ignored() {
        let mut walk = Walk::new();
        walk.go(300, 1.0, 0.0);
        walk.push(500.0, 5.0); // salto di 500 m
        walk.push(800.0, 80.0); // punto impreciso
        walk.go(300, 1.0, 0.0);
        let stats = walk.stats(&[]);
        assert!(close(stats.distance_m, 598.0, 0.02), "{stats:?}");
    }

    #[test]
    fn a_wrong_first_point_is_dropped() {
        let mut walk = Walk::new();
        walk.push(1000.0, 5.0);
        walk.go(600, 1.0, 0.0);
        let stats = walk.stats(&[]);
        assert!(close(stats.distance_m, 594.0, 0.02), "{stats:?}");
    }

    #[test]
    fn nothing_counts_across_a_pause() {
        let mut walk = Walk::new();
        walk.go(300, 1.0, 0.0);
        let pause = Pause {
            start_ms: walk.time_ms,
            end_ms: Some(walk.time_ms + 600_000),
        };
        walk.go(600, 3.5, 0.0);
        walk.go(300, 1.0, 0.0);
        let stats = walk.stats(&[pause]);
        assert!(close(stats.distance_m, 600.0, 0.02), "{stats:?}");
        assert!(close(stats.moving_ms as f64, 600_000.0, 0.03), "{stats:?}");
        assert_eq!(clean(&walk.points, &[pause]).len(), 2);
    }

    #[test]
    fn a_noisy_climb() {
        let mut walk = Walk::new();
        walk.go(3000, 1.0, 0.2);
        let stats = walk.stats(&[]);
        assert!(close(stats.gain_m, 600.0, 0.05), "{stats:?}");
        assert!(stats.loss_m < 20.0, "{stats:?}");
        assert!(close(stats.max_ele_m.unwrap(), 1600.0, 0.01), "{stats:?}");
    }

    #[test]
    fn standing_still_for_an_hour_with_a_jumpy_gps() {
        let mut walk = Walk::new();
        walk.stay(3600);
        let stats = walk.stats(&[]);
        assert!(stats.distance_m < 20.0, "{stats:?}");
        assert!(stats.moving_ms < 60_000, "{stats:?}");
    }

    #[test]
    fn a_false_start_far_away_is_dropped() {
        let mut walk = Walk::new();
        walk.north_m = -1_500_000.0;
        walk.ele_m = 337.0;
        walk.stay(16);
        walk.north_m = 0.0;
        walk.ele_m = 1450.0;
        walk.go(600, 1.0, 0.2);
        let stats = walk.stats(&[]);
        assert!(close(stats.distance_m, 594.0, 0.02), "{stats:?}");
        assert!(close(stats.gain_m, 119.0, 0.08), "{stats:?}");
        assert!(stats.min_ele_m.unwrap() > 1400.0, "{stats:?}");
    }

    #[test]
    fn a_long_walk_before_a_jump_is_kept_without_the_jump() {
        let mut walk = Walk::new();
        walk.go(600, 1.0, 0.0);
        walk.north_m += 100_000.0;
        walk.go(600, 1.0, 0.0);
        let stats = walk.stats(&[]);
        assert!(close(stats.distance_m, 1194.0, 0.02), "{stats:?}");
        assert_eq!(clean(&walk.points, &[]).len(), 2);
    }

    #[test]
    fn no_elevation_counts_across_a_pause() {
        let mut walk = Walk::new();
        walk.go(300, 1.0, 0.0);
        let pause = Pause {
            start_ms: walk.time_ms,
            end_ms: Some(walk.time_ms + 600_000),
        };
        walk.go(600, 3.0, 0.8);
        walk.go(300, 1.0, 0.0);
        let stats = walk.stats(&[pause]);
        assert!(stats.gain_m < 20.0, "{stats:?}");
        assert!(close(stats.max_ele_m.unwrap(), 1480.0, 0.01), "{stats:?}");
    }

    #[test]
    fn the_terrain_replaces_a_shifted_gps() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.gps_offset_m = -47.0;
        walk.go(3000, 1.0, 0.2);
        let stats = walk.stats(&[]);
        assert!(close(stats.gain_m, 600.0, 0.03), "{stats:?}");
        assert!(stats.loss_m < 5.0, "{stats:?}");
        assert!(close(stats.min_ele_m.unwrap(), 1000.0, 0.01), "{stats:?}");
    }

    #[test]
    fn leaving_the_zone_adds_no_steps() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.gps_offset_m = -47.0;
        walk.go(600, 1.0, 0.2);
        walk.terrain = false;
        walk.go(600, 1.0, 0.2);
        walk.terrain = true;
        walk.go(600, 1.0, 0.2);
        let stats = walk.stats(&[]);
        assert!(close(stats.gain_m, 360.0, 0.05), "{stats:?}");
        assert!(stats.loss_m < 10.0, "{stats:?}");
    }

    #[test]
    fn the_barometer_counts_small_ups_and_downs() {
        let mut walk = Walk::new();
        walk.barometer = true;
        for _ in 0..10 {
            walk.go(60, 1.0, 4.0 / 60.0);
            walk.go(60, 1.0, -4.0 / 60.0);
        }
        let stats = walk.stats(&[]);
        assert!(close(stats.gain_m, 40.0, 0.2), "{stats:?}");
        assert!(close(stats.loss_m, 40.0, 0.2), "{stats:?}");
    }

    #[test]
    fn a_weather_change_is_not_a_climb() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.barometer = true;
        walk.drift_hpa_per_h = -1.5;
        walk.go(7200, 1.0, 0.0);
        let stats = walk.stats(&[]);
        assert!(stats.gain_m < 8.0, "{stats:?}");
        assert!(stats.loss_m < 8.0, "{stats:?}");
    }

    #[test]
    fn the_barometer_is_anchored_to_the_terrain() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.barometer = true;
        walk.gps_offset_m = -47.0;
        walk.weather_hpa = 10.0;
        walk.go(3000, 1.0, 0.2);
        let stats = walk.stats(&[]);
        assert!(close(stats.gain_m, 600.0, 0.03), "{stats:?}");
        assert!(stats.loss_m < 5.0, "{stats:?}");
        assert!(close(stats.min_ele_m.unwrap(), 1000.0, 0.01), "{stats:?}");
    }

    #[test]
    fn a_barometer_reset_after_a_gap_is_not_a_descent() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.barometer = true;
        walk.ele_m = 1495.0;
        walk.go(300, 1.0, 0.0);
        walk.time_ms += 300_000;
        walk.weather_hpa = 1013.25 - pressure_at(1495.0);
        walk.go(300, 1.0, 0.0);
        let stats = walk.stats(&[]);
        assert!(stats.gain_m < 10.0 && stats.loss_m < 10.0, "{stats:?}");
        assert!(close(stats.min_ele_m.unwrap(), 1495.0, 0.01), "{stats:?}");
    }

    #[test]
    fn a_lasting_pressure_step_is_not_a_climb() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.barometer = true;
        walk.go(300, 1.0, 0.0);
        walk.weather_hpa = -20.0;
        walk.go(300, 1.0, 0.0);
        let stats = walk.stats(&[]);
        assert!(stats.gain_m < 10.0 && stats.loss_m < 10.0, "{stats:?}");
    }

    #[test]
    fn the_track_splits_at_pauses() {
        let mut walk = Walk::new();
        walk.go(300, 1.0, 0.0);
        let pause = Pause {
            start_ms: walk.time_ms,
            end_ms: Some(walk.time_ms + 600_000),
        };
        walk.go(600, 3.5, 0.0);
        walk.go(300, 1.0, 0.0);
        let track = walk.analysis(&[pause]).track;
        assert_eq!(track.len(), 2);
        let north = |lat: f64| (lat - 45.5) * METERS_PER_DEGREE;
        assert!(north(track[0][0].lat).abs() < 5.0, "{:?}", track[0][0]);
        assert!(close(north(track[1].last().unwrap().lat), 2700.0, 0.01));
    }

    #[test]
    fn the_profile_follows_distance_and_elevation() {
        let mut walk = Walk::new();
        walk.go(1500, 1.0, 0.2);
        let pause = Pause {
            start_ms: walk.time_ms,
            end_ms: Some(walk.time_ms + 300_000),
        };
        walk.time_ms += 300_000;
        walk.go(1500, 1.0, 0.2);
        let analysis = walk.analysis(&[pause]);
        let profile = &analysis.profile;
        assert!(profile.len() <= MAX_PROFILE_POINTS, "{}", profile.len());
        assert!(
            profile
                .windows(2)
                .all(|w| w[1].distance_m >= w[0].distance_m)
        );
        let last = profile.last().unwrap();
        assert!(
            close(last.distance_m, analysis.stats.distance_m, 0.001),
            "{last:?}"
        );
        assert_eq!(Some(last.ele_m), analysis.stats.current_ele_m);
        assert!(close(last.ele_m, 1600.0, 0.01), "{last:?}");
    }

    #[test]
    fn the_current_elevation_and_its_source() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.barometer = true;
        walk.weather_hpa = 10.0;
        walk.go(1000, 1.0, 0.2);
        let stats = walk.stats(&[]);
        assert_eq!(stats.current_source, Some(ElevationSource::Barometer));
        assert!(
            close(stats.current_ele_m.unwrap(), 1200.0, 0.005),
            "{stats:?}"
        );

        let mut without = Walk::new();
        without.go(100, 1.0, 0.0);
        assert_eq!(
            without.stats(&[]).current_source,
            Some(ElevationSource::Gps)
        );
    }

    #[test]
    fn exported_points_carry_the_combined_elevation() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.gps_offset_m = -47.0;
        walk.go(600, 1.0, 0.2);
        let segments = elevated_segments(&walk.points, &[], &walk.pressure);
        assert_eq!(segments.len(), 1);
        assert_eq!(segments[0].len(), walk.points.len());
        assert!(segments[0].iter().all(|(_, ele)| ele.is_some()));
        let last = segments[0].last().unwrap().1.unwrap();
        assert!(close(last, 1120.0, 0.005), "{last}");
    }

    #[test]
    fn the_ascent_rate_counts_only_climbing_time() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.go(1500, 1.0, 0.2);
        walk.stay(900);
        walk.go(1500, 1.0, 0.2);
        let insights = walk.analysis(&[]).insights;
        let rate = insights.ascent_rate.unwrap();
        assert!(close(rate, 720.0, 0.05), "{insights:?}");
        assert_eq!(insights.descent_rate, None);
    }

    #[test]
    fn only_long_stops_between_moving_count() {
        let mut walk = Walk::new();
        walk.go(600, 1.0, 0.0);
        walk.stay(600);
        walk.go(600, 1.0, 0.0);
        walk.stay(60);
        walk.go(300, 1.0, 0.0);
        walk.stay(600);
        let insights = walk.analysis(&[]).insights;
        assert_eq!(insights.stops, 1, "{insights:?}");
        assert!(
            close(insights.stopped_ms as f64, 600_000.0, 0.1),
            "{insights:?}"
        );
    }

    #[test]
    fn the_highest_point_and_when() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.go(1000, 1.0, 0.2);
        walk.go(1000, 1.0, -0.2);
        let highest = walk.analysis(&[]).insights.highest.unwrap();
        assert!(close(highest.ele_m, 1200.0, 0.005), "{highest:?}");
        assert!((highest.time_ms - 1_000_000).abs() < 30_000, "{highest:?}");
    }

    #[test]
    fn splits_of_a_kilometre() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.go(2500, 1.0, 0.1);
        let splits = walk.analysis(&[]).insights.splits;
        assert_eq!(splits.len(), 3, "{splits:?}");
        assert_eq!(splits[0].distance_m, 1000.0);
        assert!(
            close(splits[0].moving_ms as f64, 1_000_000.0, 0.03),
            "{splits:?}"
        );
        assert!(
            close(splits[1].ele_change_m.unwrap(), 100.0, 0.05),
            "{splits:?}"
        );
        assert!(splits[2].distance_m < 1000.0, "{splits:?}");
    }

    #[test]
    fn stopped_after_a_minute_without_moving() {
        let mut walk = Walk::new();
        walk.go(300, 1.0, 0.0);
        assert_eq!(walk.stats(&[]).stopped_since_ms, None);
        walk.stay(120);
        let since = walk.stats(&[]).stopped_since_ms.unwrap();
        assert!((since - 300_000).abs() <= 15_000, "{since}");
    }

    #[test]
    fn profile_points_carry_their_time() {
        let mut walk = Walk::new();
        walk.go(600, 1.0, 0.1);
        let profile = walk.analysis(&[]).profile;
        assert!(profile.windows(2).all(|w| w[1].time_ms >= w[0].time_ms));
        assert_eq!(profile.last().unwrap().time_ms, walk.time_ms);
    }

    #[test]
    fn the_steepest_grades() {
        let mut walk = Walk::new();
        walk.terrain = true;
        walk.go(600, 1.0, 0.2); // 20% in salita
        walk.go(600, 1.0, -0.3); // 30% in discesa
        let insights = walk.analysis(&[]).insights;
        assert!(
            close(insights.steepest_ascent.unwrap(), 20.0, 0.15),
            "{insights:?}"
        );
        assert!(
            close(insights.steepest_descent.unwrap(), 30.0, 0.15),
            "{insights:?}"
        );
    }
}
