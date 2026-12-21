use std::path::Path;
use std::sync::{Arc, Mutex, MutexGuard};

use stonemark_offline::terrain::Terrain;
use stonemark_tracking as tracking;

#[derive(Debug, thiserror::Error, uniffi::Error)]
#[uniffi(flat_error)]
pub enum TrackingError {
    #[error("attività non trovata")]
    NotFound,
    #[error("attività già finita")]
    Finished,
    #[error("c'è già un'attività in corso")]
    AlreadyRecording,
    #[error("{0}")]
    Storage(String),
}

impl From<tracking::Error> for TrackingError {
    fn from(error: tracking::Error) -> Self {
        match error {
            tracking::Error::NotFound(_) => TrackingError::NotFound,
            tracking::Error::Finished(_) => TrackingError::Finished,
            tracking::Error::AlreadyRecording(_) => TrackingError::AlreadyRecording,
            other => TrackingError::Storage(other.to_string()),
        }
    }
}

#[derive(uniffi::Record)]
pub struct ActivityInfo {
    pub id: i64,
    pub started_ms: i64,
    pub ended_ms: Option<i64>,
    pub name: Option<String>,
}

#[derive(uniffi::Record)]
pub struct ActivityEntry {
    pub info: ActivityInfo,
    pub distance_m: f64,
    pub total_ms: i64,
    pub moving_ms: i64,
    pub gain_m: f64,
    pub loss_m: f64,
    pub min_ele_m: Option<f64>,
    pub max_ele_m: Option<f64>,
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

#[derive(uniffi::Record)]
pub struct HighestPoint {
    pub ele_m: f64,
    pub time_ms: i64,
}

#[derive(uniffi::Record)]
pub struct Split {
    pub distance_m: f64,
    pub moving_ms: i64,
    pub ele_change_m: Option<f64>,
}

#[derive(uniffi::Record)]
pub struct InterruptedActivity {
    pub info: ActivityInfo,
    pub last_point_ms: Option<i64>,
}

#[derive(uniffi::Record)]
pub struct ActivityInsights {
    pub ascent_rate: Option<f64>,
    pub descent_rate: Option<f64>,
    pub stops: u32,
    pub stopped_ms: i64,
    pub paused_ms: i64,
    pub highest: Option<HighestPoint>,
    pub splits: Vec<Split>,
    pub standard_ms: Option<i64>,
    pub steepest_ascent: Option<f64>,
    pub steepest_descent: Option<f64>,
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

#[derive(uniffi::Record)]
pub struct RecordedPoint {
    pub time_ms: i64,
    pub lat: f64,
    pub lon: f64,
    pub accuracy_m: Option<f64>,
    pub gps_ele_m: Option<f64>,
    pub speed_mps: Option<f64>,
}

#[derive(uniffi::Record)]
pub struct RecordingAlerts {
    pub driving_since_ms: Option<i64>,
    pub walking_in_pause_since_ms: Option<i64>,
    pub driving_in_pause_since_ms: Option<i64>,
}

#[derive(uniffi::Record)]
pub struct PressureSample {
    pub time_ms: i64,
    pub hpa: f64,
}

#[derive(uniffi::Record)]
pub struct PauseInterval {
    pub start_ms: i64,
    pub end_ms: Option<i64>,
}

#[derive(uniffi::Record)]
pub struct ActivityStats {
    pub distance_m: f64,
    pub total_ms: i64,
    pub moving_ms: i64,
    pub gain_m: f64,
    pub loss_m: f64,
    pub max_ele_m: Option<f64>,
    pub min_ele_m: Option<f64>,
    pub current_ele_m: Option<f64>,
    pub current_source: Option<ElevationSource>,
    pub stopped_since_ms: Option<i64>,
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

#[derive(uniffi::Enum)]
pub enum ElevationSource {
    Barometer,
    Terrain,
    Gps,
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

#[derive(uniffi::Record)]
pub struct TrackSegment {
    pub lat: Vec<f64>,
    pub lon: Vec<f64>,
    pub time_ms: Vec<i64>,
}

#[derive(uniffi::Record)]
pub struct ProfilePoint {
    pub distance_m: f64,
    pub ele_m: f64,
    pub time_ms: i64,
}

#[derive(uniffi::Record)]
pub struct ActivitySummary {
    pub stats: ActivityStats,
    pub track: Vec<TrackSegment>,
    pub profile: Vec<ProfilePoint>,
    pub insights: ActivityInsights,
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

#[derive(uniffi::Object)]
pub struct ActivityStore {
    store: Mutex<tracking::Store>,
    terrain: Mutex<Terrain>,
}

#[uniffi::export]
impl ActivityStore {
    #[uniffi::constructor]
    pub fn open(path: String, offline_root: String) -> Result<Arc<Self>, TrackingError> {
        Ok(Arc::new(ActivityStore {
            store: Mutex::new(tracking::Store::open(path)?),
            terrain: Mutex::new(Terrain::offline(Path::new(&offline_root))),
        }))
    }

    pub fn start(&self, started_ms: i64) -> Result<i64, TrackingError> {
        Ok(self.lock().start(started_ms)?)
    }

    pub fn current(&self) -> Result<Option<ActivityInfo>, TrackingError> {
        Ok(self.lock().current()?.map(Into::into))
    }

    pub fn activity(&self, id: i64) -> Result<Option<ActivityInfo>, TrackingError> {
        Ok(self.lock().activity(id)?.map(Into::into))
    }

    pub fn activities(&self) -> Result<Vec<ActivityInfo>, TrackingError> {
        Ok(self
            .lock()
            .activities()?
            .into_iter()
            .map(Into::into)
            .collect())
    }

    pub fn add_points(&self, id: i64, points: Vec<RecordedPoint>) -> Result<(), TrackingError> {
        let points: Vec<tracking::Point> = {
            let mut terrain = self.terrain();
            terrain.reload();
            points
                .into_iter()
                .map(|p| {
                    let terrain_ele_m = terrain.elevation(p.lat, p.lon);
                    point(p, terrain_ele_m)
                })
                .collect()
        };
        Ok(self.lock().add_points(id, &points)?)
    }

    pub fn add_pressure(&self, id: i64, samples: Vec<PressureSample>) -> Result<(), TrackingError> {
        let samples: Vec<tracking::Pressure> = samples.into_iter().map(Into::into).collect();
        Ok(self.lock().add_pressure(id, &samples)?)
    }

    pub fn pause(&self, id: i64, at_ms: i64) -> Result<(), TrackingError> {
        Ok(self.lock().pause(id, at_ms)?)
    }

    pub fn resume(&self, id: i64, at_ms: i64) -> Result<(), TrackingError> {
        Ok(self.lock().resume(id, at_ms)?)
    }

    pub fn finish(&self, id: i64, ended_ms: i64) -> Result<(), TrackingError> {
        let missing = self.lock().points_without_terrain(id)?;
        if !missing.is_empty() {
            let heights: Vec<(i64, f64)> = {
                let mut terrain = self.terrain();
                terrain.reload();
                missing
                    .iter()
                    .filter_map(|p| Some((p.time_ms, terrain.elevation(p.lat, p.lon)?)))
                    .collect()
            };
            self.lock().set_terrain(id, &heights)?;
        }
        let mut store = self.lock();
        store.finish(id, ended_ms)?;
        if let Some(activity) = store.activity(id)? {
            let _ = tracking::summarize(&mut store, &activity);
        }
        Ok(())
    }

    pub fn points(&self, id: i64) -> Result<Vec<RecordedPoint>, TrackingError> {
        Ok(self
            .lock()
            .points(id)?
            .into_iter()
            .map(Into::into)
            .collect())
    }

    pub fn pressure(&self, id: i64) -> Result<Vec<PressureSample>, TrackingError> {
        Ok(self
            .lock()
            .pressure(id)?
            .into_iter()
            .map(Into::into)
            .collect())
    }

    pub fn pauses(&self, id: i64) -> Result<Vec<PauseInterval>, TrackingError> {
        Ok(self
            .lock()
            .pauses(id)?
            .into_iter()
            .map(Into::into)
            .collect())
    }

    pub fn stats(&self, id: i64) -> Result<ActivityStats, TrackingError> {
        Ok(self.analysis(id)?.stats.into())
    }

    pub fn summary(&self, id: i64) -> Result<ActivitySummary, TrackingError> {
        Ok(self.analysis(id)?.into())
    }

    pub fn rename(&self, id: i64, name: Option<String>) -> Result<(), TrackingError> {
        Ok(self.lock().rename(id, name.as_deref())?)
    }

    pub fn delete(&self, id: i64) -> Result<(), TrackingError> {
        Ok(self.lock().delete(id)?)
    }

    pub fn history(&self) -> Result<Vec<ActivityEntry>, TrackingError> {
        let mut store = self.lock();
        Ok(tracking::history(&mut store)?
            .into_iter()
            .map(Into::into)
            .collect())
    }

    pub fn gpx(&self, id: i64, name: String) -> Result<String, TrackingError> {
        let store = self.lock();
        let activity = store.activity(id)?.ok_or(TrackingError::NotFound)?;
        let segments = tracking::elevated_segments(
            &store.points(id)?,
            &store.pauses(id)?,
            &store.pressure(id)?,
        );
        Ok(tracking::gpx(&name, activity.started_ms, &segments))
    }

    pub fn interrupted(&self) -> Result<Option<InterruptedActivity>, TrackingError> {
        let store = self.lock();
        let Some(activity) = store.current()? else {
            return Ok(None);
        };
        let last_point_ms = store.last_point_ms(activity.id)?;
        Ok(Some(InterruptedActivity {
            info: activity.into(),
            last_point_ms,
        }))
    }

    pub fn last_point_ms(&self, id: i64) -> Result<Option<i64>, TrackingError> {
        Ok(self.lock().last_point_ms(id)?)
    }

    pub fn finish_interrupted(&self, id: i64) -> Result<(), TrackingError> {
        let ended_ms = {
            let store = self.lock();
            let activity = store.activity(id)?.ok_or(TrackingError::NotFound)?;
            let last_point = store.last_point_ms(id)?;
            let open_pause = store
                .pauses(id)?
                .last()
                .filter(|p| p.end_ms.is_none())
                .map(|p| p.start_ms);
            [Some(activity.started_ms), last_point, open_pause]
                .into_iter()
                .flatten()
                .max()
                .unwrap_or(activity.started_ms)
        };
        self.finish(id, ended_ms)
    }

    pub fn alerts(&self, id: i64) -> Result<RecordingAlerts, TrackingError> {
        let store = self.lock();
        let a = tracking::alerts(&store.points(id)?, &store.pauses(id)?);
        Ok(RecordingAlerts {
            driving_since_ms: a.driving_since_ms,
            walking_in_pause_since_ms: a.walking_in_pause_since_ms,
            driving_in_pause_since_ms: a.driving_in_pause_since_ms,
        })
    }

    pub fn trim(&self, id: i64, from_ms: i64, to_ms: i64) -> Result<(), TrackingError> {
        let mut store = self.lock();
        store.trim(id, from_ms, to_ms)?;
        let activity = store.activity(id)?.ok_or(TrackingError::NotFound)?;
        tracking::summarize(&mut store, &activity)?;
        Ok(())
    }

    pub fn delete_points(&self, id: i64, from_ms: i64, to_ms: i64) -> Result<(), TrackingError> {
        Ok(self.lock().delete_points(id, from_ms, to_ms)?)
    }
}

impl ActivityStore {
    fn lock(&self) -> MutexGuard<'_, tracking::Store> {
        self.store
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
    }

    fn analysis(&self, id: i64) -> Result<tracking::Analysis, TrackingError> {
        let store = self.lock();
        let activity = store.activity(id)?.ok_or(TrackingError::NotFound)?;
        let points = store.points(id)?;
        let pauses = store.pauses(id)?;
        let pressure = store.pressure(id)?;
        Ok(tracking::analyze(&activity, &points, &pauses, &pressure))
    }

    fn terrain(&self) -> MutexGuard<'_, Terrain> {
        self.terrain
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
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

fn point(p: RecordedPoint, terrain_ele_m: Option<f64>) -> tracking::Point {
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
