use stonemark_geo::elevation_stats;

use super::thresholds::ELEVATION_MEDIAN_WINDOW;

pub struct Elevation {
    pub gain_m: f64,
    pub loss_m: f64,
    pub max_m: Option<f64>,
    pub min_m: Option<f64>,
}

pub fn elevation(series: &[f64], threshold_m: f64) -> Elevation {
    let smooth = median(series, ELEVATION_MEDIAN_WINDOW);
    let stats = elevation_stats(smooth.iter().copied(), threshold_m);
    Elevation {
        gain_m: stats.gain_m,
        loss_m: stats.loss_m,
        max_m: smooth.iter().copied().reduce(f64::max),
        min_m: smooth.iter().copied().reduce(f64::min),
    }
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
