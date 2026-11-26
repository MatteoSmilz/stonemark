#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Score {
    pub name: f64,
    pub class: f64,
    pub importance: f64,
    pub distance: f64,
    pub total: f64,
}

pub const NAME_WEIGHT: f64 = 0.45;
pub const CLASS_WEIGHT: f64 = 0.25;
pub const IMPORTANCE_WEIGHT: f64 = 0.15;
pub const DISTANCE_WEIGHT: f64 = 0.15;

pub const DISTANCE_HALF_KM: f64 = 50.0;

const EARTH_RADIUS_KM: f64 = 6371.0;

pub fn score(name: f64, class_weight: i64, importance: f64, distance_km: Option<f64>) -> Score {
    let class = (class_weight as f64 / 100.0).clamp(0.0, 1.0);
    let distance = distance_km.map_or(0.0, |km| 1.0 / (1.0 + km / DISTANCE_HALF_KM));
    let total = NAME_WEIGHT * name
        + CLASS_WEIGHT * class
        + IMPORTANCE_WEIGHT * importance
        + DISTANCE_WEIGHT * distance;
    Score {
        name,
        class,
        importance,
        distance,
        total,
    }
}

pub fn distance_km(lon1: f64, lat1: f64, lon2: f64, lat2: f64) -> f64 {
    let (lat1, lat2) = (lat1.to_radians(), lat2.to_radians());
    let (d_lat, d_lon) = (lat2 - lat1, (lon2 - lon1).to_radians());
    let a = (d_lat / 2.0).sin().powi(2) + lat1.cos() * lat2.cos() * (d_lon / 2.0).sin().powi(2);
    2.0 * EARTH_RADIUS_KM * a.sqrt().asin()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn aosta_is_about_100_km_from_turin() {
        let km = distance_km(7.3155, 45.7370, 7.6869, 45.0703);
        assert!((75.0..85.0).contains(&km), "{km}");
    }

    #[test]
    fn closer_is_better_and_no_position_means_no_distance() {
        let near = score(1.0, 75, 0.5, Some(1.0));
        let far = score(1.0, 75, 0.5, Some(200.0));
        assert!(near.total > far.total);
        assert_eq!(score(1.0, 75, 0.5, None).distance, 0.0);
    }
}
