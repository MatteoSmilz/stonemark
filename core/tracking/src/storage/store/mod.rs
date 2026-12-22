mod editing;
mod reading;
mod recording;
mod totals;

#[cfg(test)]
mod tests;

use std::path::Path;

use rusqlite::{Connection, OptionalExtension, Row};

use super::schema;
use crate::error::{Error, Result};
use crate::model::Activity;

pub use totals::{SavedTotals, StoredActivity};

pub struct Store {
    conn: Connection,
}

const ACTIVITY_COLUMNS: &str = "id, started_ms, ended_ms, name";

impl Store {
    pub fn open(path: impl AsRef<Path>) -> Result<Store> {
        let mut conn = Connection::open(path)?;
        conn.pragma_update_and_check(None, "journal_mode", "WAL", |row| row.get::<_, String>(0))?;
        conn.pragma_update(None, "synchronous", "FULL")?;
        conn.pragma_update(None, "foreign_keys", true)?;
        schema::migrate(&mut conn)?;
        Ok(Store { conn })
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
}

fn activity(row: &Row) -> rusqlite::Result<Activity> {
    Ok(Activity {
        id: row.get(0)?,
        started_ms: row.get(1)?,
        ended_ms: row.get(2)?,
        name: row.get(3)?,
    })
}
