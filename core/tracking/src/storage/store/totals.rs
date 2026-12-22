use rusqlite::params;

use super::{Store, activity};
use crate::error::{Error, Result};
use crate::model::{Activity, Totals};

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
}
