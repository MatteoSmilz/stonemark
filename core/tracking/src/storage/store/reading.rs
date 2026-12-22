use super::Store;
use crate::error::Result;
use crate::model::{Pause, Point, Pressure};

impl Store {
    pub fn points(&self, id: i64) -> Result<Vec<Point>> {
        self.select_points(id, "")
    }

    pub fn points_without_terrain(&self, id: i64) -> Result<Vec<Point>> {
        self.select_points(id, "AND terrain_ele_m IS NULL")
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

    pub fn last_point_ms(&self, id: i64) -> Result<Option<i64>> {
        Ok(self.conn.query_row(
            "SELECT max(time_ms) FROM point WHERE activity = ?1",
            [id],
            |row| row.get(0),
        )?)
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
}
