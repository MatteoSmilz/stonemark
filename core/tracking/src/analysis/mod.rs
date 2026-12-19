mod altitude;
mod clean;
mod distance;
mod elevation;
mod moving;
mod smooth;
mod thresholds;

pub use clean::clean;

use crate::model::{Activity, Pause, Point, Pressure};
use elevation::Elevation;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Stats {
    pub distance_m: f64,
    pub total_ms: i64,
    pub moving_ms: i64,
    pub gain_m: f64,
    pub loss_m: f64,
    pub max_ele_m: Option<f64>,
    pub min_ele_m: Option<f64>,
}

pub fn analyze(
    activity: &Activity,
    points: &[Point],
    pauses: &[Pause],
    pressure: &[Pressure],
) -> Stats {
    let segments = clean(points, pauses);
    let mut distance_m = 0.0;
    let mut moving_ms = 0;
    let mut climb = Elevation::empty();
    for segment in &segments {
        let steps = distance::steps(&smooth::smooth(segment));
        distance_m += steps.iter().map(|step| step.meters).sum::<f64>();
        moving_ms += moving::moving_ms(&steps);
        climb.add(elevation::from_samples(&altitude::altitudes(
            segment, pressure,
        )));
    }
    let end_ms = activity
        .ended_ms
        .or_else(|| points.last().map(|p| p.time_ms))
        .unwrap_or(activity.started_ms);
    Stats {
        distance_m,
        total_ms: (end_ms - activity.started_ms).max(0),
        moving_ms,
        gain_m: climb.gain_m,
        loss_m: climb.loss_m,
        max_ele_m: climb.max_m,
        min_ele_m: climb.min_m,
    }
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

        fn stats(&self, pauses: &[Pause]) -> Stats {
            let activity = Activity {
                id: 1,
                started_ms: 0,
                ended_ms: Some(self.time_ms),
                name: None,
            };
            analyze(&activity, &self.points, pauses, &self.pressure)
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
}
