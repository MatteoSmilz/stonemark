use std::collections::HashMap;
use std::path::Path;

use crate::error::Result;
use crate::index::Index;
use crate::index::feature::Feature;
use crate::index::national::{Lookup, NationalIndex};
use crate::query::Query;
use crate::ranking::name_match::name_score;
use crate::ranking::score::{distance_km, score};
use crate::ranking::{SearchResult, grouping};

#[derive(Clone, Debug, PartialEq)]
pub enum NationalStatus {
    Searched,
    NeedsMoreLetters,
    Unavailable(String),
}

pub struct SearchOutcome {
    pub results: Vec<SearchResult>,
    pub national: Option<NationalStatus>,
}

pub struct Searcher {
    indexes: Vec<Index>,
    national: Option<NationalIndex>,
}

impl Searcher {
    pub fn open(paths: &[impl AsRef<Path>]) -> Result<Searcher> {
        let indexes = paths
            .iter()
            .map(|path| Index::open(path.as_ref()))
            .collect::<Result<_>>()?;
        Ok(Searcher {
            indexes,
            national: None,
        })
    }

    pub fn with_national(mut self, national: NationalIndex) -> Searcher {
        self.national = Some(national);
        self
    }

    pub fn search(
        &self,
        text: &str,
        near: Option<(f64, f64)>,
        limit: usize,
    ) -> Result<Vec<SearchResult>> {
        Ok(self.run(text, near, limit, false)?.results)
    }

    pub fn search_all(
        &self,
        text: &str,
        near: Option<(f64, f64)>,
        limit: usize,
    ) -> Result<SearchOutcome> {
        self.run(text, near, limit, true)
    }

    pub fn class_label(&self, class: &str) -> Option<String> {
        self.national
            .as_ref()
            .and_then(|national| national.class_label(class))
            .or_else(|| {
                self.indexes
                    .iter()
                    .find_map(|index| index.class_label(class))
            })
    }

    fn run(
        &self,
        text: &str,
        near: Option<(f64, f64)>,
        limit: usize,
        national: bool,
    ) -> Result<SearchOutcome> {
        let Some(query) = Query::parse(text) else {
            return Ok(SearchOutcome {
                results: Vec::new(),
                national: None,
            });
        };
        let mut ranking = Ranking {
            query: &query,
            near,
            best: HashMap::new(),
        };
        for index in &self.indexes {
            for feature in index.candidates(&query)? {
                let importance = index.relative_importance(&feature);
                ranking.add(feature, importance);
            }
        }
        let status = match (&self.national, national) {
            (Some(index), true) => Some(match index.candidates(&query) {
                Ok(Lookup::Found(features)) => {
                    for feature in features {
                        let importance = index.relative_importance(&feature);
                        ranking.add(feature, importance);
                    }
                    NationalStatus::Searched
                }
                Ok(Lookup::NeedsMoreLetters) => NationalStatus::NeedsMoreLetters,
                Err(error) => NationalStatus::Unavailable(error.to_string()),
            }),
            _ => None,
        };
        Ok(SearchOutcome {
            results: ranking.finish(limit),
            national: status,
        })
    }

    pub fn describe_class(&self, class: &str) -> Option<String> {
        self.class_label(class).or_else(|| {
            self.national
                .as_ref()
                .and_then(|national| national.load_class_label(class))
        })
    }
}

struct Ranking<'a> {
    query: &'a Query,
    near: Option<(f64, f64)>,
    best: HashMap<String, SearchResult>,
}

impl Ranking<'_> {
    fn add(&mut self, feature: Feature, importance: f64) {
        let name = name_score(&feature.names(), &self.query.words);
        if name == 0.0 {
            return;
        }
        let distance = self
            .near
            .map(|(lon, lat)| distance_km(lon, lat, feature.lon, feature.lat));
        let score = score(name, feature.weight, importance, distance);
        let better = self
            .best
            .get(&feature.osm)
            .is_none_or(|current| score.total > current.score.total);
        if better {
            self.best.insert(
                feature.osm.clone(),
                SearchResult {
                    feature,
                    score,
                    similar: 0,
                },
            );
        }
    }

    fn finish(self, limit: usize) -> Vec<SearchResult> {
        let mut results: Vec<SearchResult> = self.best.into_values().collect();
        results.sort_by(|a, b| b.score.total.total_cmp(&a.score.total));
        let mut grouped = grouping::group(results);
        grouped.truncate(limit);
        grouped
    }
}

#[cfg(test)]
mod tests {
    use rusqlite::Connection;

    use super::*;

    #[derive(Clone, Copy)]
    struct Row<'a> {
        osm: &'a str,
        layer: &'a str,
        class: &'a str,
        name: &'a str,
        other_names: &'a str,
        lon: f64,
        lat: f64,
        weight: i64,
        importance: i64,
    }

    fn index(path: &Path, rows: &[Row]) {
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
        for row in rows {
            db.execute(
                "INSERT INTO feature (osm, layer, class, name, other_names, lon, lat, weight, importance)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9)",
                rusqlite::params![
                    row.osm, row.layer, row.class, row.name, row.other_names, row.lon, row.lat, row.weight, row.importance
                ],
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
        let summit = Row {
            osm: "n1",
            layer: "peak",
            class: "peak",
            name: "Mont Blanc / Monte Bianco",
            other_names: "Monte Bianco|Mont Blanc",
            lon: 6.865,
            lat: 45.832,
            weight: 75,
            importance: 1_800_480,
        };
        let hut = Row {
            osm: "n2",
            layer: "poi",
            class: "alpine_hut",
            name: "Rifugio Monte Bianco",
            other_names: "",
            lon: 6.93,
            lat: 45.79,
            weight: 78,
            importance: 20,
        };
        let other_peak = Row {
            osm: "n3",
            name: "Monte Bianco di Courmayeur",
            other_names: "",
            lon: 6.86,
            lat: 45.83,
            importance: 1_000_000,
            ..summit
        };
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

    #[test]
    fn national_results_join_local_ones_and_a_place_in_both_comes_once() {
        use std::path::PathBuf;
        use std::sync::Arc;
        use std::sync::atomic::AtomicUsize;

        use crate::index::national::tests::{Memory, build, row};

        let dir =
            std::env::temp_dir().join(format!("stonemark-search-national-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let hut = Row {
            osm: "n2",
            layer: "poi",
            class: "alpine_hut",
            name: "Rifugio Brioschi",
            other_names: "",
            lon: 9.4,
            lat: 45.9,
            weight: 78,
            importance: 10,
        };
        index(&dir.join("zone.sqlite"), &[hut]);

        let source = Memory {
            bytes: build(&[
                ("brio", vec![row("n2", "Rifugio Brioschi", &[])]),
                ("bios", vec![row("n9", "Bivacco Brioschi", &["Biosch"])]),
                ("rif", vec![row("n2", "Rifugio Brioschi", &[])]),
            ]),
            reads: Arc::new(AtomicUsize::new(0)),
        };
        let searcher = Searcher::open(&[dir.join("zone.sqlite")])
            .unwrap()
            .with_national(NationalIndex::new(Box::new(source), None::<PathBuf>));

        let local = searcher.search("rifugio brio", None, 10).unwrap();
        assert_eq!(local.len(), 1);

        let all = searcher.search_all("rifugio brio", None, 10).unwrap();
        assert_eq!(all.national, Some(NationalStatus::Searched));
        assert_eq!(all.results.len(), 1);
        assert_eq!(
            searcher.class_label("alpine_hut").as_deref(),
            Some("Rifugio")
        );

        let short = searcher.search_all("ri", None, 10).unwrap();
        assert_eq!(short.national, Some(NationalStatus::NeedsMoreLetters));
    }
}
