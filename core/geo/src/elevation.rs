use crate::point::TrackPoint;

#[derive(Debug, Clone, Copy, PartialEq, Default)]
pub struct ElevationStats {
    pub gain_m: f64,
    pub loss_m: f64,
}

pub fn elevation_stats(points: &[TrackPoint], threshold_m: f64) -> ElevationStats {
    let mut stats = ElevationStats::default();
    let mut elevations = points.iter().filter_map(|p| p.ele);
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

    fn at(ele: f64) -> TrackPoint {
        TrackPoint::test_point(45.0, 7.0, ele)
    }

    #[test]
    fn gps_noise_does_not_create_elevation_gain() {
        let pts: Vec<_> = (0..100)
            .map(|i| at(1000.0 + if i % 2 == 0 { 2.0 } else { -2.0 }))
            .collect();
        let s = elevation_stats(&pts, 5.0);
        assert_eq!(s, ElevationStats::default());
    }

    #[test]
    fn steady_climb_is_counted() {
        let pts: Vec<_> = (0..=100).map(|i| at(1000.0 + i as f64)).collect();
        let s = elevation_stats(&pts, 5.0);
        assert_eq!(s.gain_m, 100.0);
        assert_eq!(s.loss_m, 0.0);
    }

    #[test]
    fn track_without_elevation_has_zero_stats() {
        let mut p = at(0.0);
        p.ele = None;
        assert_eq!(elevation_stats(&[p, p, p], 5.0), ElevationStats::default());
    }
}
