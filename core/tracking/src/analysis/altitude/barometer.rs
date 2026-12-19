use super::super::thresholds::{
    MAX_PRESSURE_GAP_MS, MAX_REJECTED_IN_A_ROW, MAX_VERTICAL_SPEED_MPS, OFFSET_STEP_MS,
    OFFSET_WINDOW_MS,
};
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

#[derive(Clone, Copy, Debug, PartialEq)]
struct Reading {
    time_ms: i64,
    hpa: f64,
    run: usize,
}

pub fn heights(segment: &[Point], pressure: &[Pressure]) -> Vec<Option<(f64, usize)>> {
    let readings = readings(pressure);
    segment
        .iter()
        .map(|p| at(&readings, p.time_ms).map(|(hpa, run)| (standard_altitude_m(hpa), run)))
        .collect()
}

fn readings(pressure: &[Pressure]) -> Vec<Reading> {
    let mut readings: Vec<Reading> = Vec::with_capacity(pressure.len());
    let mut run = 0;
    let mut rejected = 0;
    let mut previous_ms: Option<i64> = None;
    for sample in pressure {
        let step_ms = previous_ms.map(|previous| sample.time_ms - previous);
        previous_ms = Some(sample.time_ms);
        if let Some(last) = readings.last() {
            let elapsed_ms = sample.time_ms - last.time_ms;
            if elapsed_ms <= 0 {
                continue;
            }
            if elapsed_ms > MAX_PRESSURE_GAP_MS {
                run += 1;
            } else {
                let step_s = step_ms.unwrap_or(elapsed_ms).max(1) as f64 / 1000.0;
                let climb_m =
                    (standard_altitude_m(sample.hpa) - standard_altitude_m(last.hpa)).abs();
                if climb_m / step_s > MAX_VERTICAL_SPEED_MPS {
                    if rejected < MAX_REJECTED_IN_A_ROW {
                        rejected += 1;
                        continue;
                    }
                    run += 1;
                }
            }
        }
        rejected = 0;
        readings.push(Reading {
            time_ms: sample.time_ms,
            hpa: sample.hpa,
            run,
        });
    }
    readings
}

fn at(readings: &[Reading], time_ms: i64) -> Option<(f64, usize)> {
    let i = readings.partition_point(|r| r.time_ms < time_ms);
    let before = i.checked_sub(1).map(|j| &readings[j]);
    let after = readings.get(i);
    if let (Some(a), Some(b)) = (before, after)
        && a.run == b.run
        && b.time_ms - a.time_ms <= MAX_PRESSURE_GAP_MS
    {
        let t = (time_ms - a.time_ms) as f64 / (b.time_ms - a.time_ms) as f64;
        return Some((a.hpa + t * (b.hpa - a.hpa), a.run));
    }
    [before, after]
        .into_iter()
        .flatten()
        .filter(|r| (r.time_ms - time_ms).abs() <= MAX_PRESSURE_GAP_MS / 2)
        .min_by_key(|r| (r.time_ms - time_ms).abs())
        .map(|r| (r.hpa, r.run))
}

pub fn offsets(run: &[Point], heights: &[f64], reference: &[Option<Sample>]) -> Vec<f64> {
    let differences: Vec<(i64, f64)> = run
        .iter()
        .zip(heights)
        .zip(reference)
        .filter_map(|((p, height), reference)| {
            Some((p.time_ms, reference.as_ref()?.ele_m - height))
        })
        .collect();
    let (Some(first), Some(last)) = (run.first(), run.last()) else {
        return Vec::new();
    };
    let Some(overall) = median(differences.iter().map(|(_, d)| *d).collect()) else {
        return vec![0.0; run.len()];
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
    run.iter()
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

    fn samples(values: &[(i64, f64)]) -> Vec<Pressure> {
        values
            .iter()
            .map(|&(time_ms, hpa)| Pressure { time_ms, hpa })
            .collect()
    }

    fn runs(readings: &[Reading]) -> Vec<usize> {
        readings.iter().map(|r| r.run).collect()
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
        let readings = readings(&samples(&[(0, 900.0), (5000, 899.0)]));
        assert_eq!(at(&readings, 2500), Some((899.5, 0)));
    }

    #[test]
    fn far_from_any_sample_there_is_no_pressure() {
        let readings = readings(&samples(&[(0, 900.0), (60_000, 899.0)]));
        assert_eq!(at(&readings, 30_000), None);
        assert_eq!(at(&readings, 10_000), Some((900.0, 0)));
        assert_eq!(at(&readings, 100_000), None);
    }

    #[test]
    fn a_single_spike_is_dropped() {
        let pressure = samples(&[(0, 900.0), (5000, 900.0), (10_000, 1013.0), (15_000, 900.0)]);
        let readings = readings(&pressure);
        assert_eq!(readings.len(), 3);
        assert_eq!(runs(&readings), [0, 0, 0]);
    }

    #[test]
    fn a_lasting_step_starts_a_new_run() {
        let mut values: Vec<(i64, f64)> = (0..5).map(|i| (i * 5000, 900.0)).collect();
        values.extend((5..15).map(|i| (i * 5000, 1013.0)));
        let readings = readings(&samples(&values));
        assert_eq!(readings.len(), 10);
        assert_eq!(runs(&readings), [0, 0, 0, 0, 0, 1, 1, 1, 1, 1]);
    }

    #[test]
    fn a_gap_starts_a_new_run() {
        let pressure = samples(&[
            (0, 849.5),
            (5000, 849.5),
            (300_000, 1013.3),
            (305_000, 1013.3),
        ]);
        assert_eq!(runs(&readings(&pressure)), [0, 0, 1, 1]);
    }

    #[test]
    fn the_offset_follows_a_slow_drift() {
        let run: Vec<Point> = (0..3600).map(|i| point(i * 2000)).collect();
        let heights: Vec<f64> = run
            .iter()
            .map(|p| 950.0 + 12.0 * p.time_ms as f64 / 3_600_000.0)
            .collect();
        let reference = vec![
            Some(Sample {
                time_ms: 0,
                ele_m: 1000.0,
                source: Source::Terrain,
            });
            run.len()
        ];
        let offsets = offsets(&run, &heights, &reference);
        for (height, offset) in heights.iter().zip(&offsets) {
            let anchored = height + offset;
            assert!((anchored - 1000.0).abs() < 3.0, "{anchored}");
        }
    }

    #[test]
    fn a_smaller_lasting_step_also_starts_a_new_run() {
        let mut values: Vec<(i64, f64)> = (0..5).map(|i| (i * 5000, 900.0)).collect();
        values.extend((5..15).map(|i| (i * 5000, 880.0)));
        let readings = readings(&samples(&values));
        assert_eq!(runs(&readings), [0, 0, 0, 0, 0, 1, 1, 1, 1, 1]);
    }
}
