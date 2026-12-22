use rusqlite::{OptionalExtension, params};

use super::Store;
use crate::error::{Error, Result};
use crate::model::{Point, Pressure};

impl Store {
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
}
