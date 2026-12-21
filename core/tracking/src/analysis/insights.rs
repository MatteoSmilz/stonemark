use stonemark_geo::elevation_runs;

use super::altitude::Sample;
use super::distance::Step;
use super::moving::is_moving;
use super::thresholds::{
    GRADE_MIN_DISTANCE_M, MIN_LAST_SPLIT_M, MIN_RATE_MS, MIN_STOP_MS, SPLIT_M,
    STANDARD_ASCENT_M_PER_H, STANDARD_DESCENT_M_PER_H, STANDARD_FLAT_KM_PER_H,
};
use crate::model::{Activity, Pause};

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Highest {
    pub ele_m: f64,
    pub time_ms: i64,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Split {
    pub distance_m: f64,
    pub moving_ms: i64,
    pub ele_change_m: Option<f64>,
}

#[derive(Clone, Debug, Default, PartialEq)]
pub struct Insights {
    pub ascent_rate: Option<f64>,
    pub descent_rate: Option<f64>,
    pub stops: u32,
    pub stopped_ms: i64,
    pub paused_ms: i64,
    pub highest: Option<Highest>,
    pub splits: Vec<Split>,
    pub standard_ms: Option<i64>,
    pub steepest_ascent: Option<f64>,
    pub steepest_descent: Option<f64>,
}

pub struct Segment {
    pub steps: Vec<Step>,
    pub heights: Vec<Sample>,
    pub profile: Vec<super::ProfilePoint>,
}

pub fn insights(
    segments: &[Segment],
    activity: &Activity,
    pauses: &[Pause],
    distance_m: f64,
    gain_m: f64,
    loss_m: f64,
) -> Insights {
    let (ascent_rate, descent_rate) = rates(segments);
    let (stops, stopped_ms) = stops(segments);
    let (steepest_ascent, steepest_descent) = grades(segments);
    Insights {
        ascent_rate,
        descent_rate,
        stops,
        stopped_ms,
        paused_ms: paused_ms(activity, pauses),
        highest: highest(segments),
        splits: splits(segments),
        standard_ms: standard_ms(distance_m, gain_m, loss_m),
        steepest_ascent,
        steepest_descent,
    }
}

fn grades(segments: &[Segment]) -> (Option<f64>, Option<f64>) {
    let (mut up, mut down): (Option<f64>, Option<f64>) = (None, None);
    for segment in segments {
        let profile = &segment.profile;
        let mut j = 0;
        for i in 0..profile.len() {
            j = j.max(i);
            while j < profile.len()
                && profile[j].distance_m - profile[i].distance_m < GRADE_MIN_DISTANCE_M
            {
                j += 1;
            }
            let Some(end) = profile.get(j) else { break };
            let grade =
                (end.ele_m - profile[i].ele_m) / (end.distance_m - profile[i].distance_m) * 100.0;
            if grade > 0.0 {
                up = Some(up.map_or(grade, |u| u.max(grade)));
            } else {
                down = Some(down.map_or(-grade, |d| d.max(-grade)));
            }
        }
    }
    (up, down)
}

fn rates(segments: &[Segment]) -> (Option<f64>, Option<f64>) {
    let (mut up_m, mut up_ms, mut down_m, mut down_ms) = (0.0, 0, 0.0, 0);
    for segment in segments {
        for run in segment.heights.chunk_by(|a, b| a.source == b.source) {
            let series: Vec<f64> = run.iter().map(|s| s.ele_m).collect();
            for (from, to) in elevation_runs(&series, run[0].source.threshold_m()) {
                let change = series[to] - series[from];
                let ms = moving_between(&segment.steps, run[from].time_ms, run[to].time_ms);
                if change > 0.0 {
                    up_m += change;
                    up_ms += ms;
                } else {
                    down_m -= change;
                    down_ms += ms;
                }
            }
        }
    }
    (rate(up_m, up_ms), rate(down_m, down_ms))
}

fn rate(meters: f64, ms: i64) -> Option<f64> {
    (ms >= MIN_RATE_MS).then(|| meters / (ms as f64 / 3_600_000.0))
}

fn moving_between(steps: &[Step], from_ms: i64, to_ms: i64) -> i64 {
    steps
        .iter()
        .filter(|step| is_moving(step))
        .map(|step| (step.to_ms.min(to_ms) - step.from_ms.max(from_ms)).max(0))
        .sum()
}

fn stops(segments: &[Segment]) -> (u32, i64) {
    let (mut count, mut total) = (0, 0);
    for segment in segments {
        let mut last_moving_ms: Option<i64> = None;
        for step in segment.steps.iter().filter(|step| is_moving(step)) {
            if let Some(last) = last_moving_ms {
                let still = step.from_ms - last;
                if still >= MIN_STOP_MS {
                    count += 1;
                    total += still;
                }
            }
            last_moving_ms = Some(step.to_ms);
        }
    }
    (count, total)
}

fn paused_ms(activity: &Activity, pauses: &[Pause]) -> i64 {
    pauses
        .iter()
        .filter_map(|pause| Some(pause.end_ms.or(activity.ended_ms)? - pause.start_ms))
        .map(|ms| ms.max(0))
        .sum()
}

fn highest(segments: &[Segment]) -> Option<Highest> {
    segments
        .iter()
        .flat_map(|segment| &segment.heights)
        .max_by(|a, b| a.ele_m.total_cmp(&b.ele_m))
        .map(|sample| Highest {
            ele_m: sample.ele_m,
            time_ms: sample.time_ms,
        })
}

fn splits(segments: &[Segment]) -> Vec<Split> {
    let heights: Vec<&Sample> = segments
        .iter()
        .flat_map(|segment| &segment.heights)
        .collect();
    let mut splits = Vec::new();
    let mut start_ms: Option<i64> = None;
    let mut walked_m = 0.0;
    let mut moving_ms = 0.0;
    let mut last_ms = 0;
    for step in segments.iter().flat_map(|segment| &segment.steps) {
        let start = *start_ms.get_or_insert(step.from_ms);
        let mut split_start = start;
        let ms_per_m = (step.to_ms - step.from_ms) as f64 / step.meters;
        let moving = is_moving(step);
        let mut from_ms = step.from_ms as f64;
        let mut left_m = step.meters;
        while walked_m + left_m >= SPLIT_M {
            let part_m = SPLIT_M - walked_m;
            let at_ms = from_ms + part_m * ms_per_m;
            if moving {
                moving_ms += at_ms - from_ms;
            }
            splits.push(Split {
                distance_m: SPLIT_M,
                moving_ms: moving_ms.round() as i64,
                ele_change_m: change(&heights, split_start, at_ms as i64),
            });
            split_start = at_ms as i64;
            start_ms = Some(split_start);
            walked_m = 0.0;
            moving_ms = 0.0;
            from_ms = at_ms;
            left_m -= part_m;
        }
        walked_m += left_m;
        if moving {
            moving_ms += step.to_ms as f64 - from_ms;
        }
        last_ms = step.to_ms;
    }
    if walked_m >= MIN_LAST_SPLIT_M
        && let Some(start) = start_ms
    {
        splits.push(Split {
            distance_m: walked_m,
            moving_ms: moving_ms.round() as i64,
            ele_change_m: change(&heights, start, last_ms),
        });
    }
    splits
}

fn change(heights: &[&Sample], from_ms: i64, to_ms: i64) -> Option<f64> {
    Some(ele_at(heights, to_ms)? - ele_at(heights, from_ms)?)
}

fn ele_at(heights: &[&Sample], time_ms: i64) -> Option<f64> {
    let i = heights.partition_point(|h| h.time_ms < time_ms);
    match (i.checked_sub(1).map(|j| heights[j]), heights.get(i)) {
        (Some(a), Some(b)) if b.time_ms > a.time_ms => {
            let t = (time_ms - a.time_ms) as f64 / (b.time_ms - a.time_ms) as f64;
            Some(a.ele_m + t * (b.ele_m - a.ele_m))
        }
        (_, Some(b)) => Some(b.ele_m),
        (Some(a), None) => Some(a.ele_m),
        (None, None) => None,
    }
}

pub fn standard_ms(distance_m: f64, gain_m: f64, loss_m: f64) -> Option<i64> {
    if distance_m < SPLIT_M {
        return None;
    }
    let flat_h = distance_m / 1000.0 / STANDARD_FLAT_KM_PER_H;
    let vertical_h = gain_m / STANDARD_ASCENT_M_PER_H + loss_m / STANDARD_DESCENT_M_PER_H;
    let hours = flat_h.max(vertical_h) + flat_h.min(vertical_h) / 2.0;
    Some((hours * 3_600_000.0).round() as i64)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_standard_time_of_the_signposts() {
        assert_eq!(standard_ms(4000.0, 600.0, 0.0), Some(9_000_000));
        assert_eq!(standard_ms(500.0, 0.0, 0.0), None);
    }
}
