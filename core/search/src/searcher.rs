use std::collections::HashMap;
use std::path::Path;

use crate::error::Result;
use crate::index::Index;
use crate::query::Query;
use crate::ranking::name_match::name_score;
use crate::ranking::score::{distance_km, score};
use crate::ranking::{SearchResult, grouping};

pub struct Searcher {
    indexes: Vec<Index>,
}

impl Searcher {
    pub fn open(paths: &[impl AsRef<Path>]) -> Result<Searcher> {
        let indexes = paths
            .iter()
            .map(|path| Index::open(path.as_ref()))
            .collect::<Result<_>>()?;
        Ok(Searcher { indexes })
    }

    pub fn search(
        &self,
        text: &str,
        near: Option<(f64, f64)>,
        limit: usize,
    ) -> Result<Vec<SearchResult>> {
        let Some(query) = Query::parse(text) else {
            return Ok(Vec::new());
        };
        let mut best: HashMap<String, SearchResult> = HashMap::new();
        for index in &self.indexes {
            for feature in index.candidates(&query)? {
                let name = name_score(&feature.names(), &query.words);
                if name == 0.0 {
                    continue;
                }
                let distance =
                    near.map(|(lon, lat)| distance_km(lon, lat, feature.lon, feature.lat));
                let score = score(
                    name,
                    feature.weight,
                    index.relative_importance(&feature),
                    distance,
                );
                let better = best
                    .get(&feature.osm)
                    .is_none_or(|current| score.total > current.score.total);
                if better {
                    best.insert(
                        feature.osm.clone(),
                        SearchResult {
                            feature,
                            score,
                            similar: 0,
                        },
                    );
                }
            }
        }
        let mut results: Vec<SearchResult> = best.into_values().collect();
        results.sort_by(|a, b| b.score.total.total_cmp(&a.score.total));
        let mut grouped = grouping::group(results);
        grouped.truncate(limit);
        Ok(grouped)
    }
}

#[cfg(test)]
mod tests {
    use rusqlite::Connection;

    use super::*;

    fn index(path: &Path, rows: &[(&str, &str, &str, &str, &str, f64, f64, i64, i64)]) {
        let db = Connection::open(path).unwrap();
        db.execute_batch(
            "CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL);
             INSERT INTO metadata VALUES ('schema', '1'), ('zone', 'prova');
             CREATE TABLE feature (id INTEGER PRIMARY KEY, osm TEXT, layer TEXT, class TEXT, name TEXT,
                 other_names TEXT, lon REAL, lat REAL, ele INTEGER, population INTEGER, weight INTEGER, importance INTEGER);
             CREATE VIRTUAL TABLE feature_search USING fts5(name, other_names, content = 'feature',
                 content_rowid = 'id', tokenize = 'unicode61 remove_diacritics 2', prefix = '2 3 4');",
        )
        .unwrap();
        for &(osm, layer, class, name, other_names, lon, lat, weight, importance) in rows {
            db.execute(
                "INSERT INTO feature (osm, layer, class, name, other_names, lon, lat, weight, importance)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9)",
                rusqlite::params![osm, layer, class, name, other_names, lon, lat, weight, importance],
            )
            .unwrap();
        }
        db.execute(
            "INSERT INTO feature_search (feature_search) VALUES ('rebuild')",
            [],
        )
        .unwrap();
    }

    #[test]
    fn the_summit_comes_before_the_hut_and_duplicates_across_indexes_are_merged() {
        let dir = std::env::temp_dir().join(format!("stonemark-search-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let summit = (
            "n1",
            "peak",
            "peak",
            "Mont Blanc / Monte Bianco",
            "Monte Bianco|Mont Blanc",
            6.865,
            45.832,
            75,
            1_800_480,
        );
        let hut = (
            "n2",
            "poi",
            "alpine_hut",
            "Rifugio Monte Bianco",
            "",
            6.93,
            45.79,
            78,
            20,
        );
        let other_peak = (
            "n3",
            "peak",
            "peak",
            "Monte Bianco di Courmayeur",
            "",
            6.86,
            45.83,
            75,
            1_000_000,
        );
        index(&dir.join("a.sqlite"), &[summit, hut, other_peak]);
        index(&dir.join("b.sqlite"), &[summit]);

        let searcher = Searcher::open(&[dir.join("a.sqlite"), dir.join("b.sqlite")]).unwrap();
        let results = searcher.search("monte bianco", None, 10).unwrap();

        let names: Vec<&str> = results
            .iter()
            .map(|result| result.feature.name.as_str())
            .collect();
        assert_eq!(
            names,
            [
                "Mont Blanc / Monte Bianco",
                "Monte Bianco di Courmayeur",
                "Rifugio Monte Bianco"
            ]
        );
    }
}
