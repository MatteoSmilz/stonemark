mod barometer;
mod reference;

#[cfg(test)]
pub use barometer::pressure_at;

use super::thresholds::{
    BAROMETER_ELEVATION_THRESHOLD_M, GPS_ELEVATION_THRESHOLD_M, TERRAIN_ELEVATION_THRESHOLD_M,
};
use crate::model::{Point, Pressure};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Source {
    Barometer,
    Terrain,
    Gps,
}

impl Source {
    pub fn threshold_m(self) -> f64 {
        match self {
            Source::Barometer => BAROMETER_ELEVATION_THRESHOLD_M,
            Source::Terrain => TERRAIN_ELEVATION_THRESHOLD_M,
            Source::Gps => GPS_ELEVATION_THRESHOLD_M,
        }
    }
}

#[derive(Clone, Copy, Debug)]
pub struct Sample {
    pub time_ms: i64,
    pub ele_m: f64,
    pub source: Source,
}

pub fn altitudes(segment: &[Point], pressure: &[Pressure]) -> Vec<Sample> {
    let reference = reference::reference(segment);
    let baro = barometer::heights(segment, pressure);
    let mut samples = Vec::with_capacity(segment.len());
    let mut i = 0;
    while i < segment.len() {
        let Some((_, run)) = baro[i] else {
            samples.extend(reference[i]);
            i += 1;
            continue;
        };
        let end = i + baro[i..]
            .iter()
            .take_while(|b| matches!(b, Some((_, r)) if *r == run))
            .count();
        let heights: Vec<f64> = baro[i..end].iter().flatten().map(|(h, _)| *h).collect();
        let offsets = barometer::offsets(&segment[i..end], &heights, &reference[i..end]);
        samples.extend(segment[i..end].iter().zip(&heights).zip(offsets).map(
            |((p, height), offset)| Sample {
                time_ms: p.time_ms,
                ele_m: height + offset,
                source: Source::Barometer,
            },
        ));
        i = end;
    }
    samples
}

fn median(mut values: Vec<f64>) -> Option<f64> {
    if values.is_empty() {
        return None;
    }
    values.sort_by(f64::total_cmp);
    Some(values[values.len() / 2])
}

#[cfg(test)]
mod tests {
    use super::*;

    fn point(time_ms: i64, terrain: f64) -> Point {
        Point {
            time_ms,
            lat: 45.5,
            lon: 7.3,
            accuracy_m: Some(5.0),
            gps_ele_m: Some(terrain),
            speed_mps: None,
            terrain_ele_m: Some(terrain),
        }
    }

    #[test]
    fn without_pressure_the_reference_is_used() {
        let points: Vec<Point> = (0..10).map(|i| point(i * 2000, 1000.0)).collect();
        let samples = altitudes(&points, &[]);
        assert_eq!(samples.len(), 10);
        assert!(samples.iter().all(|s| s.source == Source::Terrain));
    }

    #[test]
    fn a_gap_in_the_pressure_falls_back_to_the_reference() {
        let points: Vec<Point> = (0..100).map(|i| point(i * 2000, 1000.0)).collect();
        // Pressione solo nei primi 100 s: dopo, il riferimento
        let pressure: Vec<Pressure> = (0..20)
            .map(|i| Pressure {
                time_ms: i * 5000,
                hpa: pressure_at(900.0),
            })
            .collect();
        let samples = altitudes(&points, &pressure);
        assert_eq!(samples[10].source, Source::Barometer);
        assert_eq!(samples[90].source, Source::Terrain);
        assert!(
            (samples[10].ele_m - 1000.0).abs() < 0.01,
            "{:?}",
            samples[10]
        );
    }
}
