use stonemark_geo::haversine_m;

use super::thresholds::{MIN_STEP_M, STEP_ACCURACY_FACTOR};
use crate::model::Point;

pub struct Step {
    pub from_ms: i64,
    pub to_ms: i64,
    pub meters: f64,
    pub to_index: usize,
}

pub fn steps(segment: &[Point]) -> Vec<Step> {
    let mut steps = Vec::new();
    let Some(mut anchor) = segment.first() else {
        return steps;
    };
    for (index, point) in segment.iter().enumerate().skip(1) {
        let meters = haversine_m(anchor.lat, anchor.lon, point.lat, point.lon);
        let gate = point
            .accuracy_m
            .map_or(MIN_STEP_M, |a| (a * STEP_ACCURACY_FACTOR).max(MIN_STEP_M));
        if meters >= gate {
            steps.push(Step {
                from_ms: anchor.time_ms,
                to_ms: point.time_ms,
                meters,
                to_index: index,
            });
            anchor = point;
        }
    }
    steps
}
