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
pub struct RecordedPoint {
    pub time_ms: i64,
    pub lat: f64,
    pub lon: f64,
    pub accuracy_m: Option<f64>,
    pub gps_ele_m: Option<f64>,
    pub speed_mps: Option<f64>,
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
        }
    }
}

#[derive(uniffi::Object)]
pub struct ActivityStore {
    store: Mutex<tracking::Store>,
    /// La quota del terreno sotto i punti, dalle zone scaricate
    terrain: Mutex<Terrain>,
}

#[uniffi::export]
impl ActivityStore {
    /// offline_root: la cartella delle zone scaricate, con una sottocartella per versione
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

    /// Salva i punti con la quota del terreno sotto ciascuno. Le zone si rileggono a ogni lotto:
    /// una zona scaricata durante l'escursione vale subito per i punti successivi.
    pub fn add_points(&self, id: i64, points: Vec<RecordedPoint>) -> Result<(), TrackingError> {
        // Prima il terreno, poi il database: i due lock non sono mai tenuti insieme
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
        Ok(self.lock().finish(id, ended_ms)?)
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
        let store = self.lock();
        let activity = store.activity(id)?.ok_or(TrackingError::NotFound)?;
        let points = store.points(id)?;
        let pauses = store.pauses(id)?;
        let pressure = store.pressure(id)?;
        Ok(tracking::analyze(&activity, &points, &pauses, &pressure).into())
    }

    pub fn rename(&self, id: i64, name: Option<String>) -> Result<(), TrackingError> {
        Ok(self.lock().rename(id, name.as_deref())?)
    }

    pub fn delete(&self, id: i64) -> Result<(), TrackingError> {
        Ok(self.lock().delete(id)?)
    }
}

impl ActivityStore {
    fn lock(&self) -> MutexGuard<'_, tracking::Store> {
        self.store
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner())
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
