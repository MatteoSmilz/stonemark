use crate::index::feature::Feature;
use crate::ranking::score::distance_km;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Role {
    Endpoint,
    Summit,
}

const PLACE_FACTOR: f64 = 0.5;

impl Role {
    pub fn radius_m(self) -> f64 {
        match self {
            Role::Endpoint => 500.0,
            Role::Summit => 300.0,
        }
    }

    fn factor(self, class: &str) -> Option<f64> {
        let place = matches!(class, "village" | "hamlet" | "locality" | "city");
        let allowed = match self {
            Role::Endpoint => {
                place
                    || matches!(
                        class,
                        "alpine_hut"
                            | "wilderness_hut"
                            | "shelter"
                            | "parking"
                            | "lift_station"
                            | "train_station"
                            | "camp_site"
                            | "lake"
                            | "saddle"
                            | "peak"
                    )
            }
            Role::Summit => matches!(
                class,
                "peak" | "saddle" | "alpine_hut" | "wilderness_hut" | "shelter"
            ),
        };
        allowed.then_some(if place { PLACE_FACTOR } else { 1.0 })
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct Nearby {
    pub feature: Feature,
    pub distance_m: f64,
}

pub fn nearest(
    candidates: impl IntoIterator<Item = Feature>,
    lon: f64,
    lat: f64,
    role: Role,
) -> Option<Nearby> {
    candidates
        .into_iter()
        .filter_map(|feature| {
            let factor = role.factor(&feature.class)?;
            let distance_m = distance_km(lon, lat, feature.lon, feature.lat) * 1000.0;
            (distance_m <= role.radius_m()).then_some((
                distance_m * factor,
                Nearby {
                    feature,
                    distance_m,
                },
            ))
        })
        .min_by(|a, b| a.0.total_cmp(&b.0))
        .map(|(_, nearby)| nearby)
}

#[cfg(test)]
mod tests {
    use super::*;

    const LON: f64 = 7.3155;
    const LAT: f64 = 45.7370;

    fn north(class: &str, name: &str, m: f64) -> Feature {
        Feature {
            osm: format!("n-{name}"),
            layer: "poi".into(),
            class: class.into(),
            name: name.into(),
            other_names: Vec::new(),
            lon: LON,
            lat: LAT + m / 111_195.0,
            ele: None,
            population: None,
            weight: 75,
            importance: 0,
        }
    }

    fn name(nearby: Option<Nearby>) -> Option<String> {
        nearby.map(|nearby| nearby.feature.name)
    }

    #[test]
    fn the_nearest_allowed_place_within_the_radius() {
        let candidates = vec![
            north("alpine_hut", "Rifugio Lontano", 250.0),
            north("alpine_hut", "Rifugio Vicino", 60.0),
            north("stream", "Torrent", 5.0),
        ];
        assert_eq!(
            name(nearest(candidates, LON, LAT, Role::Endpoint)).as_deref(),
            Some("Rifugio Vicino")
        );
    }

    #[test]
    fn nothing_beyond_the_radius() {
        let candidates = vec![north("peak", "Becca", 350.0)];
        assert_eq!(nearest(candidates.clone(), LON, LAT, Role::Summit), None);
        assert_eq!(
            name(nearest(candidates, LON, LAT, Role::Endpoint)).as_deref(),
            Some("Becca")
        );
    }

    #[test]
    fn a_hamlet_beats_a_slightly_closer_parking_but_not_a_much_closer_one() {
        let close_hamlet = vec![
            north("parking", "Parcheggio", 100.0),
            north("hamlet", "Valnontey", 150.0),
        ];
        assert_eq!(
            name(nearest(close_hamlet, LON, LAT, Role::Endpoint)).as_deref(),
            Some("Valnontey")
        );
        let far_hamlet = vec![
            north("parking", "Parcheggio", 100.0),
            north("hamlet", "Valnontey", 300.0),
        ];
        assert_eq!(
            name(nearest(far_hamlet, LON, LAT, Role::Endpoint)).as_deref(),
            Some("Parcheggio")
        );
    }

    #[test]
    fn a_parking_is_not_a_summit() {
        let candidates = vec![
            north("parking", "Parcheggio", 10.0),
            north("peak", "Punta", 120.0),
        ];
        assert_eq!(
            name(nearest(candidates, LON, LAT, Role::Summit)).as_deref(),
            Some("Punta")
        );
    }
}
