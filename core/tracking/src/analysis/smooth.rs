use super::thresholds::SMOOTHING_HALF_WINDOW_MS;
use crate::model::Point;

pub fn smooth(segment: &[Point]) -> Vec<Point> {
    let (Some(first), Some(last)) = (segment.first(), segment.last()) else {
        return Vec::new();
    };
    let mut smoothed = Vec::with_capacity(segment.len());
    let (mut from, mut to) = (0, 0);
    let (mut lat_sum, mut lon_sum) = (0.0, 0.0);
    for point in segment {
        let half = SMOOTHING_HALF_WINDOW_MS
            .min(point.time_ms - first.time_ms)
            .min(last.time_ms - point.time_ms);
        while to < segment.len() && segment[to].time_ms <= point.time_ms + half {
            lat_sum += segment[to].lat;
            lon_sum += segment[to].lon;
            to += 1;
        }
        while segment[from].time_ms < point.time_ms - half {
            lat_sum -= segment[from].lat;
            lon_sum -= segment[from].lon;
            from += 1;
        }
        let count = (to - from) as f64;
        smoothed.push(Point {
            lat: lat_sum / count,
            lon: lon_sum / count,
            ..*point
        });
    }
    smoothed
}
