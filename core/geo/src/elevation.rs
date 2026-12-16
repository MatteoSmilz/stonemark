#[derive(Debug, Clone, Copy, PartialEq, Default)]
pub struct ElevationStats {
    pub gain_m: f64,
    pub loss_m: f64,
}

pub fn elevation_stats(
    elevations: impl IntoIterator<Item = f64>,
    threshold_m: f64,
) -> ElevationStats {
    let mut stats = ElevationStats::default();
    let mut elevations = elevations.into_iter();
    let Some(mut reference) = elevations.next() else {
        return stats;
    };
    for ele in elevations {
        let delta = ele - reference;
        if delta >= threshold_m {
            stats.gain_m += delta;
            reference = ele;
        } else if delta <= -threshold_m {
            stats.loss_m -= delta;
            reference = ele;
        }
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
}
