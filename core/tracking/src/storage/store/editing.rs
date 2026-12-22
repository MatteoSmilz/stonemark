use rusqlite::params;

use super::Store;
use crate::error::{Error, Result};

impl Store {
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
}
