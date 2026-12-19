use super::super::thresholds::{MAX_PRESSURE_GAP_MS, OFFSET_STEP_MS, OFFSET_WINDOW_MS};
use super::{Sample, median};
use crate::model::{Point, Pressure};

const SEA_LEVEL_HPA: f64 = 1013.25;

fn standard_altitude_m(hpa: f64) -> f64 {
    44330.0 * (1.0 - (hpa / SEA_LEVEL_HPA).powf(1.0 / 5.255))
}

#[cfg(test)]
pub fn pressure_at(height_m: f64) -> f64 {
    SEA_LEVEL_HPA * (1.0 - height_m / 44330.0).powf(5.255)
}

pub fn heights(segment: &[Point], pressure: &[Pressure]) -> Vec<Option<f64>> {
    segment
        .iter()
        .map(|p| at(pressure, p.time_ms).map(standard_altitude_m))
        .collect()
}

fn at(pressure: &[Pressure], time_ms: i64) -> Option<f64> {
    let i = pressure.partition_point(|s| s.time_ms < time_ms);
    let before = i.checked_sub(1).map(|j| &pressure[j]);
    let after = pressure.get(i);
    if let (Some(a), Some(b)) = (before, after)
        && b.time_ms - a.time_ms <= MAX_PRESSURE_GAP_MS
    {
        let t = (time_ms - a.time_ms) as f64 / (b.time_ms - a.time_ms) as f64;
        return Some(a.hpa + t * (b.hpa - a.hpa));
    }
    [before, after]
        .into_iter()
        .flatten()
        .filter(|s| (s.time_ms - time_ms).abs() <= MAX_PRESSURE_GAP_MS / 2)
        .min_by_key(|s| (s.time_ms - time_ms).abs())
        .map(|s| s.hpa)
}

pub fn offsets(segment: &[Point], baro: &[Option<f64>], reference: &[Option<Sample>]) -> Vec<f64> {
    let differences: Vec<(i64, f64)> = segment
        .iter()
        .zip(baro)
        .zip(reference)
        .filter_map(|((p, baro), reference)| {
            Some((p.time_ms, reference.as_ref()?.ele_m - (*baro)?))
        })
        .collect();
    let (Some(first), Some(last)) = (segment.first(), segment.last()) else {
        return Vec::new();
    };
    let Some(overall) = median(differences.iter().map(|(_, d)| *d).collect()) else {
        return vec![0.0; segment.len()];
    };
    let start = first.time_ms;
    let steps = ((last.time_ms - start) / OFFSET_STEP_MS + 2) as usize;
    let mut grid = Vec::with_capacity(steps);
    let mut previous = overall;
    for k in 0..steps {
        let at = start + k as i64 * OFFSET_STEP_MS;
        previous = window(&differences, start, at).unwrap_or(previous);
        grid.push(previous);
    }
    segment
        .iter()
        .map(|p| {
            let elapsed = p.time_ms - start;
            let k = (elapsed / OFFSET_STEP_MS) as usize;
            let fraction = (elapsed % OFFSET_STEP_MS) as f64 / OFFSET_STEP_MS as f64;
            grid[k] + (grid[k + 1] - grid[k]) * fraction
        })
        .collect()
}

fn window(differences: &[(i64, f64)], start: i64, at: i64) -> Option<f64> {
    let to = at.max(start + OFFSET_WINDOW_MS);
    let from = to - OFFSET_WINDOW_MS;
    let lo = differences.partition_point(|(t, _)| *t < from);
    let hi = differences.partition_point(|(t, _)| *t <= to);
    median(differences[lo..hi].iter().map(|(_, d)| *d).collect())
}

#[cfg(test)]
mod tests {
    use super::super::Source;
    use super::*;

    fn point(time_ms: i64) -> Point {
        Point {
            time_ms,
            lat: 45.5,
            lon: 7.3,
            accuracy_m: Some(5.0),
            gps_ele_m: None,
            speed_mps: None,
            terrain_ele_m: None,
        }
    }

    fn sample(time_ms: i64, hpa: f64) -> Pressure {
        Pressure { time_ms, hpa }
    }

    #[test]
    fn standard_altitude_and_back() {
        for height in [0.0, 1457.0, 3000.0] {
            let back = standard_altitude_m(pressure_at(height));
            assert!((back - height).abs() < 0.01, "{height}: {back}");
        }
    }

    #[test]
    fn the_pressure_is_interpolated_between_samples() {
        let pressure = [sample(0, 900.0), sample(5000, 899.0)];
        assert_eq!(at(&pressure, 2500), Some(899.5));
    }

    #[test]
    fn far_from_any_sample_there_is_no_pressure() {
        let pressure = [sample(0, 900.0), sample(60_000, 899.0)];
        assert_eq!(at(&pressure, 30_000), None);
        assert_eq!(at(&pressure, 10_000), Some(900.0));
        assert_eq!(at(&pressure, 100_000), None);
    }

    #[test]
    fn the_offset_follows_a_slow_drift() {
        let segment: Vec<Point> = (0..3600).map(|i| point(i * 2000)).collect();
        let baro: Vec<Option<f64>> = segment
            .iter()
            .map(|p| Some(950.0 + 12.0 * p.time_ms as f64 / 3_600_000.0))
            .collect();
        let reference = vec![
            Some(Sample {
                ele_m: 1000.0,
                source: Source::Terrain,
            });
            segment.len()
        ];
        let offsets = offsets(&segment, &baro, &reference);
        for (height, offset) in baro.iter().zip(&offsets) {
            let anchored = height.unwrap() + offset;
            assert!((anchored - 1000.0).abs() < 3.0, "{anchored}");
        }
    }
}
