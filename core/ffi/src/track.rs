use crate::types::{TrackPoint, TrackSummary};
use stonemark_geo as geo;

#[uniffi::export]
pub fn summarize_track(points: Vec<TrackPoint>, threshold_m: f64) -> TrackSummary {
    let points: Vec<geo::TrackPoint> = points.into_iter().map(Into::into).collect();
    let elevation = geo::elevation_stats(&points, threshold_m);
    TrackSummary {
        distance_m: geo::distance_m(&points),
        gain_m: elevation.gain_m,
        loss_m: elevation.loss_m,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn summary_of_short_climb() {
        let points = vec![
            TrackPoint {
                lat: 45.50,
                lon: 7.30,
                ele: Some(1000.0),
                time_ms: 0,
            },
            TrackPoint {
                lat: 45.51,
                lon: 7.30,
                ele: Some(1100.0),
                time_ms: 600_000,
            },
        ];
        let s = summarize_track(points, 5.0);
        assert!((s.distance_m - 1112.0).abs() < 2.0, "got {}", s.distance_m);
        assert_eq!(s.gain_m, 100.0);
    }
}
