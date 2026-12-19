use stonemark_geo::elevation_stats;

use super::altitude::Sample;
use super::thresholds::ELEVATION_MEDIAN_WINDOW;

pub struct Elevation {
    pub gain_m: f64,
    pub loss_m: f64,
    pub max_m: Option<f64>,
    pub min_m: Option<f64>,
}

impl Elevation {
    pub fn empty() -> Elevation {
        Elevation {
            gain_m: 0.0,
            loss_m: 0.0,
            max_m: None,
            min_m: None,
        }
    }

    pub fn add(&mut self, other: Elevation) {
        self.gain_m += other.gain_m;
        self.loss_m += other.loss_m;
        self.max_m = self.max_m.into_iter().chain(other.max_m).reduce(f64::max);
        self.min_m = self.min_m.into_iter().chain(other.min_m).reduce(f64::min);
    }
}

pub fn smoothed(samples: &[Sample]) -> Vec<Sample> {
    samples
        .chunk_by(|a, b| a.source == b.source)
        .flat_map(|run| {
            let series: Vec<f64> = run.iter().map(|s| s.ele_m).collect();
            median(&series, ELEVATION_MEDIAN_WINDOW)
                .into_iter()
                .zip(run)
                .map(|(ele_m, sample)| Sample { ele_m, ..*sample })
        })
        .collect()
}

pub fn from_samples(smoothed: &[Sample]) -> Elevation {
    let mut total = Elevation::empty();
    for run in smoothed.chunk_by(|a, b| a.source == b.source) {
        let series = run.iter().map(|s| s.ele_m);
        let stats = elevation_stats(series.clone(), run[0].source.threshold_m());
        total.add(Elevation {
            gain_m: stats.gain_m,
            loss_m: stats.loss_m,
            max_m: series.clone().reduce(f64::max),
            min_m: series.reduce(f64::min),
        });
    }
    total
}

fn median(values: &[f64], window: usize) -> Vec<f64> {
    let half = window / 2;
    (0..values.len())
        .map(|i| {
            let from = i.saturating_sub(half);
            let to = (i + half + 1).min(values.len());
            let mut around = values[from..to].to_vec();
            around.sort_by(f64::total_cmp);
            around[around.len() / 2]
        })
        .collect()
}
