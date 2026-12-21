use std::path::Path;

use rusqlite::{Connection, OptionalExtension, Row, params};

use super::schema;
use crate::error::{Error, Result};
use crate::model::{Activity, Pause, Point, Pressure, Totals};

pub struct Store {
    conn: Connection,
}

const ACTIVITY_COLUMNS: &str = "id, started_ms, ended_ms, name";

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SavedTotals {
    pub version: i64,
    pub totals: Totals,
}

#[derive(Clone, Debug, PartialEq)]
pub struct StoredActivity {
    pub activity: Activity,
    pub saved: Option<SavedTotals>,
}

impl Store {
    pub fn open(path: impl AsRef<Path>) -> Result<Store> {
        let mut conn = Connection::open(path)?;
        conn.pragma_update_and_check(None, "journal_mode", "WAL", |row| row.get::<_, String>(0))?;
        conn.pragma_update(None, "synchronous", "FULL")?;
        conn.pragma_update(None, "foreign_keys", true)?;
        schema::migrate(&mut conn)?;
        Ok(Store { conn })
    }

    pub fn start(&mut self, started_ms: i64) -> Result<i64> {
        if let Some(current) = self.current()? {
            return Err(Error::AlreadyRecording(current.id));
        }
        self.conn.execute(
            "INSERT INTO activity (started_ms) VALUES (?1)",
            [started_ms],
        )?;
        Ok(self.conn.last_insert_rowid())
    }

    pub fn current(&self) -> Result<Option<Activity>> {
        let sql = format!(
            "SELECT {ACTIVITY_COLUMNS} FROM activity WHERE ended_ms IS NULL
             ORDER BY started_ms DESC LIMIT 1"
        );
        Ok(self.conn.query_row(&sql, [], activity).optional()?)
    }

    pub fn activity(&self, id: i64) -> Result<Option<Activity>> {
        let sql = format!("SELECT {ACTIVITY_COLUMNS} FROM activity WHERE id = ?1");
        Ok(self.conn.query_row(&sql, [id], activity).optional()?)
    }

    pub fn activities(&self) -> Result<Vec<Activity>> {
        let sql = format!(
            "SELECT {ACTIVITY_COLUMNS} FROM activity WHERE ended_ms IS NOT NULL
             ORDER BY started_ms DESC"
        );
        let mut statement = self.conn.prepare(&sql)?;
        let rows = statement.query_map([], activity)?;
        Ok(rows.collect::<rusqlite::Result<_>>()?)
    }

    pub fn history(&self) -> Result<Vec<StoredActivity>> {
        let mut statement = self.conn.prepare(
            "SELECT id, started_ms, ended_ms, name,
                    distance_m, moving_ms, gain_m, loss_m, min_ele_m, max_ele_m, stats_version
             FROM activity WHERE ended_ms IS NOT NULL ORDER BY started_ms DESC",
        )?;
        let rows = statement.query_map([], |row| {
            let activity = activity(row)?;
            let saved = match row.get::<_, Option<i64>>(10)? {
                None => None,
                Some(version) => Some(SavedTotals {
                    version,
                    totals: Totals {
                        distance_m: row.get(4)?,
                        total_ms: activity.ended_ms.unwrap_or(activity.started_ms)
                            - activity.started_ms,
                        moving_ms: row.get(5)?,
                        gain_m: row.get(6)?,
                        loss_m: row.get(7)?,
                        min_ele_m: row.get(8)?,
                        max_ele_m: row.get(9)?,
                    },
                }),
            };
            Ok(StoredActivity { activity, saved })
        })?;
        Ok(rows.collect::<rusqlite::Result<_>>()?)
    }

    pub fn save_totals(&mut self, id: i64, totals: &Totals, version: i64) -> Result<()> {
        let changed = self.conn.execute(
            "UPDATE activity SET distance_m = ?2, moving_ms = ?3, gain_m = ?4, loss_m = ?5,
                                 min_ele_m = ?6, max_ele_m = ?7, stats_version = ?8
             WHERE id = ?1",
            params![
                id,
                totals.distance_m,
                totals.moving_ms,
                totals.gain_m,
                totals.loss_m,
                totals.min_ele_m,
                totals.max_ele_m,
                version
            ],
        )?;
        if changed == 0 {
            return Err(Error::NotFound(id));
        }
        Ok(())
    }

    pub fn add_points(&mut self, id: i64, points: &[Point]) -> Result<()> {
        self.ensure_recording(id)?;
        let tx = self.conn.transaction()?;
        {
            let mut insert = tx.prepare_cached(
                "INSERT OR IGNORE INTO point
                 (activity, time_ms, lat, lon, accuracy_m, gps_ele_m, speed_mps, terrain_ele_m)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)",
            )?;
            for p in points {
                insert.execute(params![
                    id,
                    p.time_ms,
                    p.lat,
                    p.lon,
                    p.accuracy_m,
                    p.gps_ele_m,
                    p.speed_mps,
                    p.terrain_ele_m
                ])?;
            }
        }
        tx.commit()?;
        Ok(())
    }

    pub fn add_pressure(&mut self, id: i64, samples: &[Pressure]) -> Result<()> {
        self.ensure_recording(id)?;
        let tx = self.conn.transaction()?;
        {
            let mut insert = tx.prepare_cached(
                "INSERT OR IGNORE INTO pressure (activity, time_ms, hpa) VALUES (?1, ?2, ?3)",
            )?;
            for s in samples {
                insert.execute(params![id, s.time_ms, s.hpa])?;
            }
        }
        tx.commit()?;
        Ok(())
    }

    pub fn pause(&mut self, id: i64, at_ms: i64) -> Result<()> {
        self.ensure_recording(id)?;
        let open: Option<i64> = self
            .conn
            .query_row(
                "SELECT start_ms FROM pause WHERE activity = ?1 AND end_ms IS NULL",
                [id],
                |row| row.get(0),
            )
            .optional()?;
        if open.is_none() {
            self.conn.execute(
                "INSERT OR IGNORE INTO pause (activity, start_ms) VALUES (?1, ?2)",
                [id, at_ms],
            )?;
        }
        Ok(())
    }

    pub fn resume(&mut self, id: i64, at_ms: i64) -> Result<()> {
        self.ensure_recording(id)?;
        self.conn.execute(
            "UPDATE pause SET end_ms = ?2 WHERE activity = ?1 AND end_ms IS NULL",
            [id, at_ms],
        )?;
        Ok(())
    }

    pub fn finish(&mut self, id: i64, ended_ms: i64) -> Result<()> {
        self.ensure_recording(id)?;
        let tx = self.conn.transaction()?;
        let open: Option<i64> = tx
            .query_row(
                "SELECT start_ms FROM pause WHERE activity = ?1 AND end_ms IS NULL",
                [id],
                |row| row.get(0),
            )
            .optional()?;
        let ended_ms = open.unwrap_or(ended_ms);
        tx.execute(
            "DELETE FROM pause WHERE activity = ?1 AND end_ms IS NULL",
            [id],
        )?;
        tx.execute(
            "DELETE FROM point WHERE activity = ?1 AND time_ms > ?2",
            [id, ended_ms],
        )?;
        tx.execute(
            "DELETE FROM pressure WHERE activity = ?1 AND time_ms > ?2",
            [id, ended_ms],
        )?;
        tx.execute(
            "UPDATE activity SET ended_ms = ?2 WHERE id = ?1",
            [id, ended_ms],
        )?;
        tx.commit()?;
        self.checkpoint();
        Ok(())
    }

    pub fn trim(&mut self, id: i64, from_ms: i64, to_ms: i64) -> Result<()> {
        if self.activity(id)?.is_none() {
            return Err(Error::NotFound(id));
        }
        let tx = self.conn.transaction()?;
        tx.execute(
            "DELETE FROM point WHERE activity = ?1 AND (time_ms < ?2 OR time_ms > ?3)",
            [id, from_ms, to_ms],
        )?;
        tx.execute(
            "DELETE FROM pressure WHERE activity = ?1 AND (time_ms < ?2 OR time_ms > ?3)",
            [id, from_ms, to_ms],
        )?;
        tx.execute(
            "DELETE FROM pause WHERE activity = ?1 AND (end_ms <= ?2 OR start_ms >= ?3)",
            [id, from_ms, to_ms],
        )?;
        tx.execute(
            "UPDATE pause SET start_ms = max(start_ms, ?2), end_ms = min(end_ms, ?3) WHERE activity = ?1",
            [id, from_ms, to_ms],
        )?;
        tx.execute(
            "UPDATE activity SET started_ms = ?2, ended_ms = ?3 WHERE id = ?1",
            [id, from_ms, to_ms],
        )?;
        tx.commit()?;
        self.checkpoint();
        Ok(())
    }

    pub fn points(&self, id: i64) -> Result<Vec<Point>> {
        self.select_points(id, "")
    }

    pub fn points_without_terrain(&self, id: i64) -> Result<Vec<Point>> {
        self.select_points(id, "AND terrain_ele_m IS NULL")
    }

    pub fn set_terrain(&mut self, id: i64, heights: &[(i64, f64)]) -> Result<()> {
        let tx = self.conn.transaction()?;
        {
            let mut update = tx.prepare_cached(
                "UPDATE point SET terrain_ele_m = ?3 WHERE activity = ?1 AND time_ms = ?2",
            )?;
            for (time_ms, height) in heights {
                update.execute(params![id, time_ms, height])?;
            }
        }
        tx.commit()?;
        Ok(())
    }

    pub fn pressure(&self, id: i64) -> Result<Vec<Pressure>> {
        let mut statement = self.conn.prepare_cached(
            "SELECT time_ms, hpa FROM pressure WHERE activity = ?1 ORDER BY time_ms",
        )?;
        let rows = statement.query_map([id], |row| {
            Ok(Pressure {
                time_ms: row.get(0)?,
                hpa: row.get(1)?,
            })
        })?;
        Ok(rows.collect::<rusqlite::Result<_>>()?)
    }

    pub fn pauses(&self, id: i64) -> Result<Vec<Pause>> {
        let mut statement = self.conn.prepare_cached(
            "SELECT start_ms, end_ms FROM pause WHERE activity = ?1 ORDER BY start_ms",
        )?;
        let rows = statement.query_map([id], |row| {
            Ok(Pause {
                start_ms: row.get(0)?,
                end_ms: row.get(1)?,
            })
        })?;
        Ok(rows.collect::<rusqlite::Result<_>>()?)
    }

    pub fn rename(&mut self, id: i64, name: Option<&str>) -> Result<()> {
        let changed = self.conn.execute(
            "UPDATE activity SET name = ?2 WHERE id = ?1",
            params![id, name],
        )?;
        if changed == 0 {
            return Err(Error::NotFound(id));
        }
        self.checkpoint();
        Ok(())
    }

    pub fn delete(&mut self, id: i64) -> Result<()> {
        let changed = self
            .conn
            .execute("DELETE FROM activity WHERE id = ?1", [id])?;
        if changed == 0 {
            return Err(Error::NotFound(id));
        }
        self.checkpoint();
        Ok(())
    }

    pub fn last_point_ms(&self, id: i64) -> Result<Option<i64>> {
        Ok(self.conn.query_row(
            "SELECT max(time_ms) FROM point WHERE activity = ?1",
            [id],
            |row| row.get(0),
        )?)
    }

    fn ensure_recording(&self, id: i64) -> Result<()> {
        match self.activity(id)? {
            None => Err(Error::NotFound(id)),
            Some(Activity {
                ended_ms: Some(_), ..
            }) => Err(Error::Finished(id)),
            Some(_) => Ok(()),
        }
    }

    fn checkpoint(&self) {
        let _ = self
            .conn
            .query_row("PRAGMA wal_checkpoint(TRUNCATE)", [], |_| Ok(()));
    }

    fn select_points(&self, id: i64, filter: &str) -> Result<Vec<Point>> {
        let sql = format!(
            "SELECT time_ms, lat, lon, accuracy_m, gps_ele_m, speed_mps, terrain_ele_m
             FROM point WHERE activity = ?1 {filter} ORDER BY time_ms"
        );
        let mut statement = self.conn.prepare_cached(&sql)?;
        let rows = statement.query_map([id], |row| {
            Ok(Point {
                time_ms: row.get(0)?,
                lat: row.get(1)?,
                lon: row.get(2)?,
                accuracy_m: row.get(3)?,
                gps_ele_m: row.get(4)?,
                speed_mps: row.get(5)?,
                terrain_ele_m: row.get(6)?,
            })
        })?;
        Ok(rows.collect::<rusqlite::Result<_>>()?)
    }

    pub fn delete_points(&mut self, id: i64, from_ms: i64, to_ms: i64) -> Result<()> {
        let tx = self.conn.transaction()?;
        tx.execute(
            "DELETE FROM point WHERE activity = ?1 AND time_ms >= ?2 AND time_ms < ?3",
            [id, from_ms, to_ms],
        )?;
        tx.execute(
            "DELETE FROM pressure WHERE activity = ?1 AND time_ms >= ?2 AND time_ms < ?3",
            [id, from_ms, to_ms],
        )?;
        tx.commit()?;
        Ok(())
    }
}

fn activity(row: &Row) -> rusqlite::Result<Activity> {
    Ok(Activity {
        id: row.get(0)?,
        started_ms: row.get(1)?,
        ended_ms: row.get(2)?,
        name: row.get(3)?,
    })
}

#[cfg(test)]
mod tests {
    use std::path::PathBuf;

    use super::*;

    fn database(test: &str) -> PathBuf {
        let dir =
            std::env::temp_dir().join(format!("stonemark-tracking-{test}-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        dir.join("activities.sqlite")
    }

    fn point(time_ms: i64) -> Point {
        Point {
            time_ms,
            lat: 45.5 + time_ms as f64 / 1e7,
            lon: 7.3,
            accuracy_m: Some(5.0),
            gps_ele_m: Some(1500.0),
            speed_mps: Some(1.2),
            terrain_ele_m: None,
        }
    }

    #[test]
    fn a_new_database_gets_the_current_schema_and_reopens() {
        let path = database("schema");
        drop(Store::open(&path).unwrap());
        let store = Store::open(&path).unwrap();
        let version: i64 = store
            .conn
            .pragma_query_value(None, "user_version", |row| row.get(0))
            .unwrap();
        assert_eq!(version, schema::VERSION);
    }

    #[test]
    fn a_newer_schema_is_refused() {
        let path = database("newer");
        let store = Store::open(&path).unwrap();
        store.conn.pragma_update(None, "user_version", 99).unwrap();
        drop(store);
        assert!(matches!(
            Store::open(&path),
            Err(Error::NewerSchema { found: 99, .. })
        ));
    }

    #[test]
    fn a_version_1_database_is_migrated_keeping_its_points() {
        let path = database("migrate");
        {
            let conn = Connection::open(&path).unwrap();
            conn.execute_batch(include_str!("../../migrations/0001_activities.sql"))
                .unwrap();
            conn.pragma_update(None, "user_version", 1).unwrap();
            conn.execute("INSERT INTO activity (started_ms) VALUES (0)", [])
                .unwrap();
            conn.execute(
                "INSERT INTO point (activity, time_ms, lat, lon, gps_ele_m)
                 VALUES (1, 1000, 45.5, 7.3, 1500.0)",
                [],
            )
            .unwrap();
        }
        let store = Store::open(&path).unwrap();
        let points = store.points(1).unwrap();
        assert_eq!(points.len(), 1);
        assert_eq!(points[0].gps_ele_m, Some(1500.0));
        assert_eq!(points[0].terrain_ele_m, None);
    }

    #[test]
    fn the_terrain_elevation_is_stored_with_the_point() {
        let mut store = Store::open(database("terrain")).unwrap();
        let id = store.start(0).unwrap();
        let with_terrain = Point {
            terrain_ele_m: Some(1487.5),
            ..point(1000)
        };
        store.add_points(id, &[with_terrain, point(2000)]).unwrap();
        let stored: Vec<Option<f64>> = store
            .points(id)
            .unwrap()
            .iter()
            .map(|p| p.terrain_ele_m)
            .collect();
        assert_eq!(stored, [Some(1487.5), None]);
    }

    #[test]
    fn points_come_back_in_time_order_and_duplicates_are_ignored() {
        let mut store = Store::open(database("points")).unwrap();
        let id = store.start(0).unwrap();
        store.add_points(id, &[point(2000), point(1000)]).unwrap();
        store
            .add_points(id, &[point(1000), point(2000), point(3000)])
            .unwrap();
        let times: Vec<i64> = store
            .points(id)
            .unwrap()
            .iter()
            .map(|p| p.time_ms)
            .collect();
        assert_eq!(times, [1000, 2000, 3000]);
    }

    #[test]
    fn the_activity_in_progress_survives_reopening() {
        let path = database("resume");
        let id = {
            let mut store = Store::open(&path).unwrap();
            let id = store.start(0).unwrap();
            store.add_points(id, &[point(1000)]).unwrap();
            id
        };
        let mut store = Store::open(&path).unwrap();
        assert_eq!(store.current().unwrap().map(|a| a.id), Some(id));
        assert!(matches!(store.start(5000), Err(Error::AlreadyRecording(found)) if found == id));
        store.add_points(id, &[point(2000)]).unwrap();
        assert_eq!(store.points(id).unwrap().len(), 2);
    }

    #[test]
    fn deleting_removes_points_pressure_and_pauses() {
        let mut store = Store::open(database("delete")).unwrap();
        let id = store.start(0).unwrap();
        store.add_points(id, &[point(1000)]).unwrap();
        store
            .add_pressure(
                id,
                &[Pressure {
                    time_ms: 1000,
                    hpa: 850.0,
                }],
            )
            .unwrap();
        store.pause(id, 2000).unwrap();
        store.finish(id, 3000).unwrap();

        store.delete(id).unwrap();

        assert!(store.activity(id).unwrap().is_none());
        assert!(store.points(id).unwrap().is_empty());
        assert!(store.pressure(id).unwrap().is_empty());
        assert!(store.pauses(id).unwrap().is_empty());
        assert!(matches!(store.delete(id), Err(Error::NotFound(_))));
    }

    #[test]
    fn renaming_an_activity() {
        let mut store = Store::open(database("rename")).unwrap();
        let id = store.start(0).unwrap();
        store.rename(id, Some("Rifugio Bertone")).unwrap();
        assert_eq!(
            store.activity(id).unwrap().unwrap().name.as_deref(),
            Some("Rifugio Bertone")
        );
        assert!(matches!(
            store.rename(id + 1, None),
            Err(Error::NotFound(_))
        ));
    }

    #[test]
    fn missing_terrain_can_be_filled_later() {
        let mut store = Store::open(database("fill")).unwrap();
        let id = store.start(0).unwrap();
        let with_terrain = Point {
            terrain_ele_m: Some(1487.5),
            ..point(1000)
        };
        store
            .add_points(id, &[with_terrain, point(2000), point(3000)])
            .unwrap();
        let missing: Vec<i64> = store
            .points_without_terrain(id)
            .unwrap()
            .iter()
            .map(|p| p.time_ms)
            .collect();
        assert_eq!(missing, [2000, 3000]);

        store.set_terrain(id, &[(2000, 1490.0)]).unwrap();
        let stored: Vec<Option<f64>> = store
            .points(id)
            .unwrap()
            .iter()
            .map(|p| p.terrain_ele_m)
            .collect();
        assert_eq!(stored, [Some(1487.5), Some(1490.0), None]);
    }

    #[test]
    fn totals_are_saved_with_their_version_and_only_finished_activities_are_listed() {
        let mut store = Store::open(database("totals")).unwrap();
        let finished = store.start(0).unwrap();
        store.finish(finished, 60_000).unwrap();
        let totals = Totals {
            distance_m: 1234.0,
            total_ms: 60_000,
            moving_ms: 50_000,
            gain_m: 120.0,
            loss_m: 80.0,
            min_ele_m: Some(1000.0),
            max_ele_m: None,
        };
        store.save_totals(finished, &totals, 7).unwrap();
        store.start(100_000).unwrap();

        let history = store.history().unwrap();
        assert_eq!(history.len(), 1);
        assert_eq!(history[0].activity.id, finished);
        assert_eq!(history[0].saved, Some(SavedTotals { version: 7, totals }));
        assert!(matches!(
            store.save_totals(finished + 9, &totals, 7),
            Err(Error::NotFound(_))
        ));
    }

    #[test]
    fn finishing_moves_everything_into_the_main_file() {
        let path = database("checkpoint");
        let mut store = Store::open(&path).unwrap();
        let id = store.start(0).unwrap();
        store.add_points(id, &[point(1000), point(2000)]).unwrap();
        store.finish(id, 3000).unwrap();
        let wal = path.with_file_name("activities.sqlite-wal");
        let size = std::fs::metadata(&wal).map(|m| m.len()).unwrap_or(0);
        assert_eq!(size, 0, "WAL di {size} byte");
    }

    #[test]
    fn the_last_point_of_an_activity() {
        let mut store = Store::open(database("last")).unwrap();
        let id = store.start(0).unwrap();
        assert_eq!(store.last_point_ms(id).unwrap(), None);
        store.add_points(id, &[point(2000), point(1000)]).unwrap();
        assert_eq!(store.last_point_ms(id).unwrap(), Some(2000));
    }

    #[test]
    fn finishing_while_paused_ends_where_the_pause_began() {
        let mut store = Store::open(database("finish")).unwrap();
        let id = store.start(0).unwrap();
        store.add_points(id, &[point(500)]).unwrap();
        store.pause(id, 1000).unwrap();
        store.pause(id, 1500).unwrap();
        store.resume(id, 2000).unwrap();
        store.add_points(id, &[point(2500)]).unwrap();
        store.pause(id, 3000).unwrap();
        store.add_points(id, &[point(3500)]).unwrap();
        store.finish(id, 4000).unwrap();

        assert_eq!(
            store.pauses(id).unwrap(),
            [Pause {
                start_ms: 1000,
                end_ms: Some(2000)
            }]
        );
        assert_eq!(store.activity(id).unwrap().unwrap().ended_ms, Some(3000));
        let times: Vec<i64> = store
            .points(id)
            .unwrap()
            .iter()
            .map(|p| p.time_ms)
            .collect();
        assert_eq!(times, [500, 2500]);
        assert!(store.current().unwrap().is_none());
        assert!(matches!(
            store.add_points(id, &[point(5000)]),
            Err(Error::Finished(_))
        ));
    }

    #[test]
    fn trimming_keeps_only_the_interval() {
        let mut store = Store::open(database("trim")).unwrap();
        let id = store.start(0).unwrap();
        let points: Vec<Point> = (1..=10).map(|i| point(i * 1000)).collect();
        store.add_points(id, &points).unwrap();
        store.pause(id, 2000).unwrap();
        store.resume(id, 3000).unwrap();
        store.pause(id, 8000).unwrap();
        store.resume(id, 9500).unwrap();
        store.finish(id, 10_000).unwrap();

        store.trim(id, 2500, 9000).unwrap();

        let times: Vec<i64> = store
            .points(id)
            .unwrap()
            .iter()
            .map(|p| p.time_ms)
            .collect();
        assert_eq!(times, [3000, 4000, 5000, 6000, 7000, 8000, 9000]);
        assert_eq!(
            store.pauses(id).unwrap(),
            [
                Pause {
                    start_ms: 2500,
                    end_ms: Some(3000)
                },
                Pause {
                    start_ms: 8000,
                    end_ms: Some(9000)
                },
            ]
        );
        let activity = store.activity(id).unwrap().unwrap();
        assert_eq!((activity.started_ms, activity.ended_ms), (2500, Some(9000)));
    }

    #[test]
    fn deleting_points_in_an_interval() {
        let mut store = Store::open(database("delete-points")).unwrap();
        let id = store.start(0).unwrap();
        let points: Vec<Point> = (1..=5).map(|i| point(i * 1000)).collect();
        store.add_points(id, &points).unwrap();
        store.delete_points(id, 2000, 4000).unwrap();
        let times: Vec<i64> = store
            .points(id)
            .unwrap()
            .iter()
            .map(|p| p.time_ms)
            .collect();
        assert_eq!(times, [1000, 4000, 5000]);
    }
}
