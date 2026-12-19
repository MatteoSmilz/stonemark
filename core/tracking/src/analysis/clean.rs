use stonemark_geo::haversine_m;

use super::thresholds::{MAX_ACCURACY_M, MAX_FALSE_START_MS, MAX_REJECTED_IN_A_ROW, MAX_SPEED_MPS};
use crate::model::{Pause, Point};

pub fn clean(points: &[Point], pauses: &[Pause]) -> Vec<Vec<Point>> {
    let mut segments = Vec::new();
    let mut current: Vec<Point> = Vec::new();
    let mut current_segment = 0;
    let mut rejected = 0;

    for point in points {
        if point.accuracy_m.is_some_and(|a| a > MAX_ACCURACY_M) || in_pause(point, pauses) {
            continue;
        }
        let segment = pauses_before(point, pauses);
        if segment != current_segment {
            if !current.is_empty() {
                segments.push(std::mem::take(&mut current));
            }
            current_segment = segment;
            rejected = 0;
        }
        if let Some(last) = current.last() {
            let seconds = (point.time_ms - last.time_ms) as f64 / 1000.0;
            if seconds <= 0.0 {
                continue;
            }
            let speed = haversine_m(last.lat, last.lon, point.lat, point.lon) / seconds;
            if speed > MAX_SPEED_MPS {
                if rejected < MAX_REJECTED_IN_A_ROW {
                    rejected += 1;
                    continue;
                }
                let before = std::mem::take(&mut current);
                if !(segments.is_empty() && false_start(&before)) {
                    segments.push(before);
                }
            }
        }
        rejected = 0;
        current.push(*point);
    }
    if !current.is_empty() {
        segments.push(current);
    }
    segments
}

fn false_start(segment: &[Point]) -> bool {
    match (segment.first(), segment.last()) {
        (Some(first), Some(last)) => last.time_ms - first.time_ms < MAX_FALSE_START_MS,
        _ => true,
    }
}

fn in_pause(point: &Point, pauses: &[Pause]) -> bool {
    pauses.iter().any(|pause| {
        point.time_ms >= pause.start_ms && pause.end_ms.is_none_or(|end| point.time_ms < end)
    })
}

fn pauses_before(point: &Point, pauses: &[Pause]) -> usize {
    pauses
        .iter()
        .filter(|pause| pause.end_ms.is_some_and(|end| end <= point.time_ms))
        .count()
}
