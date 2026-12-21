use std::collections::HashMap;
use std::path::Path;

use rusqlite::{Connection, OpenFlags, Row, params};

use super::feature::Feature;
use crate::error::{Error, Result};
use crate::query::Query;

const SCHEMA: &str = "1";
const CANDIDATES: i64 = 1000;

const CANDIDATES_SQL: &str = "
SELECT f.osm, f.layer, f.class, f.name, f.other_names, f.lon, f.lat, f.ele, f.population, f.weight, f.importance
FROM feature_search
JOIN feature f ON f.id = feature_search.rowid
WHERE feature_search MATCH ?1
ORDER BY f.weight DESC, f.importance DESC
LIMIT ?2";

const METERS_PER_DEGREE: f64 = 111_320.0;

const AROUND_SQL: &str = "
SELECT osm, layer, class, name, other_names, lon, lat, ele, population, weight, importance
FROM feature
WHERE lat BETWEEN ?1 AND ?2 AND lon BETWEEN ?3 AND ?4";

pub struct Index {
    connection: Connection,
    importance_ranges: HashMap<String, (i64, i64)>,
    labels: HashMap<String, String>,
}

impl Index {
    pub fn open(path: &Path) -> Result<Index> {
        let connection = Connection::open_with_flags(path, OpenFlags::SQLITE_OPEN_READ_ONLY)?;
        let schema: String = connection.query_row(
            "SELECT value FROM metadata WHERE key = 'schema'",
            [],
            |row| row.get(0),
        )?;
        if schema != SCHEMA {
            return Err(Error::Format(format!(
                "{}: formato {schema}, atteso {SCHEMA}",
                path.display()
            )));
        }
        let mut importance_ranges = HashMap::new();
        {
            let mut statement = connection.prepare(
                "SELECT layer, min(importance), max(importance) FROM feature GROUP BY layer",
            )?;
            let rows = statement.query_map([], |row| {
                Ok((row.get::<_, String>(0)?, (row.get(1)?, row.get(2)?)))
            })?;
            for row in rows {
                let (layer, range) = row?;
                importance_ranges.insert(layer, range);
            }
        }
        let has_labels: i64 = connection.query_row(
            "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'classes'",
            [],
            |row| row.get(0),
        )?;
        let mut labels = HashMap::new();
        if has_labels > 0 {
            let mut statement = connection.prepare("SELECT class, label FROM classes")?;
            for row in statement.query_map([], |row| {
                Ok((row.get::<_, String>(0)?, row.get::<_, String>(1)?))
            })? {
                let (class, label) = row?;
                labels.insert(class, label);
            }
        }
        Ok(Index {
            connection,
            importance_ranges,
            labels,
        })
    }

    pub fn candidates(&self, query: &Query) -> Result<Vec<Feature>> {
        let mut statement = self.connection.prepare_cached(CANDIDATES_SQL)?;
        let rows = statement.query_map(params![query.fts(), CANDIDATES], feature)?;
        Ok(rows.collect::<rusqlite::Result<_>>()?)
    }

    pub fn around(&self, lon: f64, lat: f64, radius_m: f64) -> Result<Vec<Feature>> {
        let dlat = radius_m / METERS_PER_DEGREE;
        let dlon = dlat / lat.to_radians().cos().max(0.01);
        let mut statement = self.connection.prepare_cached(AROUND_SQL)?;
        let rows = statement.query_map(
            params![lat - dlat, lat + dlat, lon - dlon, lon + dlon],
            feature,
        )?;
        Ok(rows.collect::<rusqlite::Result<_>>()?)
    }

    pub fn relative_importance(&self, feature: &Feature) -> f64 {
        match self.importance_ranges.get(&feature.layer) {
            Some(&(min, max)) if max > min => {
                (feature.importance - min) as f64 / (max - min) as f64
            }
            _ => 0.5,
        }
    }

    pub fn class_label(&self, class: &str) -> Option<String> {
        self.labels.get(class).cloned()
    }
}

fn feature(row: &Row) -> rusqlite::Result<Feature> {
    let other_names: String = row.get(4)?;
    Ok(Feature {
        osm: row.get(0)?,
        layer: row.get(1)?,
        class: row.get(2)?,
        name: row.get(3)?,
        other_names: other_names
            .split('|')
            .filter(|name| !name.is_empty())
            .map(str::to_owned)
            .collect(),
        lon: row.get(5)?,
        lat: row.get(6)?,
        ele: row.get(7)?,
        population: row.get(8)?,
        weight: row.get(9)?,
        importance: row.get(10)?,
    })
}
