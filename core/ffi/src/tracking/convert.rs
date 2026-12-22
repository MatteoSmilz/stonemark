use stonemark_tracking as tracking;

use super::records::{
    ActivityEntry, ActivityInfo, ActivityInsights, ActivityStats, ActivitySummary, ElevationSource,
    HighestPoint, PauseInterval, PressureSample, ProfilePoint, RecordedPoint, Split, TrackSegment,
};

pub(super) fn point(p: RecordedPoint, terrain_ele_m: Option<f64>) -> tracking::Point {
    tracking::Point {
        time_ms: p.time_ms,
        lat: p.lat,
        lon: p.lon,
        accuracy_m: p.accuracy_m,
        gps_ele_m: p.gps_ele_m,
        speed_mps: p.speed_mps,
        terrain_ele_m,
    }
}

impl From<tracking::Activity> for ActivityInfo {
    fn from(a: tracking::Activity) -> Self {
        ActivityInfo {
            id: a.id,
            started_ms: a.started_ms,
            ended_ms: a.ended_ms,
            name: a.name,
        }
    }
}

impl From<tracking::Entry> for ActivityEntry {
    fn from(entry: tracking::Entry) -> Self {
        let t = entry.totals;
        ActivityEntry {
            info: entry.activity.into(),
            distance_m: t.distance_m,
            total_ms: t.total_ms,
            moving_ms: t.moving_ms,
            gain_m: t.gain_m,
            loss_m: t.loss_m,
            min_ele_m: t.min_ele_m,
            max_ele_m: t.max_ele_m,
        }
    }
}

impl From<tracking::Point> for RecordedPoint {
    fn from(p: tracking::Point) -> Self {
        RecordedPoint {
            time_ms: p.time_ms,
            lat: p.lat,
            lon: p.lon,
            accuracy_m: p.accuracy_m,
            gps_ele_m: p.gps_ele_m,
            speed_mps: p.speed_mps,
        }
    }
}

impl From<PressureSample> for tracking::Pressure {
    fn from(s: PressureSample) -> Self {
        tracking::Pressure {
            time_ms: s.time_ms,
            hpa: s.hpa,
        }
    }
}

impl From<tracking::Pressure> for PressureSample {
    fn from(s: tracking::Pressure) -> Self {
        PressureSample {
            time_ms: s.time_ms,
            hpa: s.hpa,
        }
    }
}

impl From<tracking::Pause> for PauseInterval {
    fn from(p: tracking::Pause) -> Self {
        PauseInterval {
            start_ms: p.start_ms,
            end_ms: p.end_ms,
        }
    }
}

impl From<tracking::ElevationSource> for ElevationSource {
    fn from(source: tracking::ElevationSource) -> Self {
        match source {
            tracking::ElevationSource::Barometer => ElevationSource::Barometer,
            tracking::ElevationSource::Terrain => ElevationSource::Terrain,
            tracking::ElevationSource::Gps => ElevationSource::Gps,
        }
    }
}

impl From<tracking::Stats> for ActivityStats {
    fn from(s: tracking::Stats) -> Self {
        ActivityStats {
            distance_m: s.distance_m,
            total_ms: s.total_ms,
            moving_ms: s.moving_ms,
            gain_m: s.gain_m,
            loss_m: s.loss_m,
            max_ele_m: s.max_ele_m,
            min_ele_m: s.min_ele_m,
            current_ele_m: s.current_ele_m,
            current_source: s.current_source.map(Into::into),
            stopped_since_ms: s.stopped_since_ms,
        }
    }
}

impl From<tracking::Insights> for ActivityInsights {
    fn from(i: tracking::Insights) -> Self {
        ActivityInsights {
            ascent_rate: i.ascent_rate,
            descent_rate: i.descent_rate,
            stops: i.stops,
            stopped_ms: i.stopped_ms,
            paused_ms: i.paused_ms,
            highest: i.highest.map(|h| HighestPoint {
                ele_m: h.ele_m,
                time_ms: h.time_ms,
            }),
            splits: i
                .splits
                .into_iter()
                .map(|s| Split {
                    distance_m: s.distance_m,
                    moving_ms: s.moving_ms,
                    ele_change_m: s.ele_change_m,
                })
                .collect(),
            standard_ms: i.standard_ms,
            steepest_ascent: i.steepest_ascent,
            steepest_descent: i.steepest_descent,
        }
    }
}

impl From<tracking::Analysis> for ActivitySummary {
    fn from(a: tracking::Analysis) -> Self {
        ActivitySummary {
            stats: a.stats.into(),
            track: a
                .track
                .into_iter()
                .map(|line| TrackSegment {
                    lat: line.iter().map(|p| p.lat).collect(),
                    lon: line.iter().map(|p| p.lon).collect(),
                    time_ms: line.iter().map(|p| p.time_ms).collect(),
                })
                .collect(),
            profile: a
                .profile
                .into_iter()
                .map(|p| ProfilePoint {
                    distance_m: p.distance_m,
                    ele_m: p.ele_m,
                    time_ms: p.time_ms,
                })
                .collect(),
            insights: a.insights.into(),
        }
    }
}
