use crate::point::TrackPoint;

const EARTH_RADIUS_M: f64 = 6_371_008.8;

pub fn haversine_m(a: &TrackPoint, b: &TrackPoint) -> f64 {
    let lat1 = a.lat.to_radians();
    let lat2 = b.lat.to_radians();
    let dlat = lat2 - lat1;
    let dlon = (b.lon - a.lon).to_radians();
    let h = (dlat / 2.0).sin().powi(2) + lat1.cos() * lat2.cos() * (dlon / 2.0).sin().powi(2);
    2.0 * EARTH_RADIUS_M * h.sqrt().asin()
}

pub fn distance_m(points: &[TrackPoint]) -> f64 {
    points.windows(2).map(|w| haversine_m(&w[0], &w[1])).sum()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn one_degree_of_latitude_is_about_111_km() {
        let a = TrackPoint::test_point(45.0, 7.0, 0.0);
        let b = TrackPoint::test_point(46.0, 7.0, 0.0);
        let d = haversine_m(&a, &b);
        assert!((d - 111_195.0).abs() < 50.0, "got {d}");
    }

    #[test]
    fn empty_or_single_point_track_has_zero_length() {
        assert_eq!(distance_m(&[]), 0.0);
        assert_eq!(distance_m(&[TrackPoint::test_point(45.0, 7.0, 0.0)]), 0.0);
    }
}
