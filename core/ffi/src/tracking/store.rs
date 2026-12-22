use std::path::Path;
use std::sync::{Arc, Mutex, MutexGuard};

use stonemark_offline::terrain::Terrain;
use stonemark_tracking as tracking;

use super::TrackingError;
use super::convert::point;
use super::records::{
    ActivityEntry, ActivityInfo, ActivityStats, ActivitySummary, InterruptedActivity,
    PauseInterval, PressureSample, RecordedPoint, RecordingAlerts,
};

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
