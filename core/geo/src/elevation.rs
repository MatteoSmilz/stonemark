#[derive(Debug, Clone, Copy, PartialEq, Default)]
pub struct ElevationStats {
    pub gain_m: f64,
    pub loss_m: f64,
}

#[derive(Clone, Copy)]
enum Trend {
    Unknown { low: f64, high: f64 },
    Up { from: f64, top: f64 },
    Down { from: f64, bottom: f64 },
}

pub fn elevation_stats(
    elevations: impl IntoIterator<Item = f64>,
    threshold_m: f64,
) -> ElevationStats {
    let mut stats = ElevationStats::default();
    let mut elevations = elevations.into_iter();
    let Some(first) = elevations.next() else {
        return stats;
    };
    let mut trend = Trend::Unknown {
        low: first,
        high: first,
    };
    for ele in elevations {
        trend = match trend {
            Trend::Unknown { low, high } => {
                if ele - low >= threshold_m {
                    Trend::Up {
                        from: low,
                        top: ele,
                    }
                } else if high - ele >= threshold_m {
                    Trend::Down {
                        from: high,
                        bottom: ele,
                    }
                } else {
                    Trend::Unknown {
                        low: low.min(ele),
                        high: high.max(ele),
                    }
                }
            }
            Trend::Up { from, top } => {
                if top - ele >= threshold_m {
                    stats.gain_m += top - from;
                    Trend::Down {
                        from: top,
                        bottom: ele,
                    }
                } else {
                    Trend::Up {
                        from,
                        top: top.max(ele),
                    }
                }
            }
            Trend::Down { from, bottom } => {
                if ele - bottom >= threshold_m {
                    stats.loss_m += from - bottom;
                    Trend::Up {
                        from: bottom,
                        top: ele,
                    }
                } else {
                    Trend::Down {
                        from,
                        bottom: bottom.min(ele),
                    }
                }
            }
        };
    }
    match trend {
        Trend::Up { from, top } => stats.gain_m += top - from,
        Trend::Down { from, bottom } => stats.loss_m += from - bottom,
        Trend::Unknown { .. } => {}
    }
    stats
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn noise_does_not_create_elevation_gain() {
        let noise = (0..100).map(|i| 1000.0 + if i % 2 == 0 { 2.0 } else { -2.0 });
        assert_eq!(elevation_stats(noise, 5.0), ElevationStats::default());
    }

    #[test]
    fn steady_climb_is_counted() {
        let s = elevation_stats((0..=100).map(|i| 1000.0 + i as f64), 5.0);
        assert_eq!(s.gain_m, 100.0);
        assert_eq!(s.loss_m, 0.0);
    }

    #[test]
    fn no_elevations_means_no_stats() {
        let s = elevation_stats(std::iter::empty(), 5.0);
        assert_eq!(s, ElevationStats::default());
    }

    #[test]
    fn a_climb_is_counted_in_full_not_in_steps() {
        let s = elevation_stats((0..=103).map(|i| 1000.0 + i as f64), 5.0);
        assert_eq!(s.gain_m, 103.0);
    }

    #[test]
    fn small_ups_and_downs_above_the_threshold_count_in_full() {
        let bump = [0.0, 1.0, 2.0, 3.0, 4.0, 3.0, 2.0, 1.0];
        let series = (0..10).flat_map(|_| bump).chain([0.0]).map(|h| 1000.0 + h);
        let s = elevation_stats(series, 3.0);
        assert_eq!(s.gain_m, 40.0);
        assert_eq!(s.loss_m, 40.0);
    }

    #[test]
    fn ups_and_downs_below_the_threshold_do_not_count() {
        let series = (0..10)
            .flat_map(|_| [0.0, 1.0, 2.0, 1.0])
            .map(|h| 1000.0 + h);
        assert_eq!(elevation_stats(series, 3.0), ElevationStats::default());
    }

    #[test]
    fn the_climb_starts_from_the_lowest_point_before_it() {
        let s = elevation_stats([1000.0, 998.0, 1004.0], 5.0);
        assert_eq!(s.gain_m, 6.0);
        assert_eq!(s.loss_m, 0.0);
    }
}
