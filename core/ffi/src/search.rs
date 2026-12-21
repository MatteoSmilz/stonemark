use std::path::PathBuf;
use std::sync::{Arc, Mutex, PoisonError};

use stonemark_offline::download::source::{HttpSource, RangeSource};
use stonemark_offline::ranges::ByteRange;
use stonemark_search::index::national::{NationalIndex, PieceSource};
use stonemark_search::ranking::SearchResult;
use stonemark_search::{NationalStatus, Searcher};

#[derive(uniffi::Record)]
pub struct SearchHit {
    pub osm: String,
    pub name: String,
    pub layer: String,
    pub feature_class: String,
    pub class_label: Option<String>,
    pub lon: f64,
    pub lat: f64,
    pub ele: Option<i64>,
    pub similar: u32,
    pub score: f64,
}

#[derive(uniffi::Enum)]
pub enum NationalSearch {
    NotUsed,
    Searched,
    NeedsMoreLetters,
    Unavailable { reason: String },
}

#[derive(uniffi::Record)]
pub struct SearchResults {
    pub hits: Vec<SearchHit>,
    pub national: NationalSearch,
}

#[derive(uniffi::Record)]
pub struct NationalIndexFile {
    pub url: String,
    pub cache_dir: String,
}

#[derive(uniffi::Enum)]
pub enum PlaceRole {
    Endpoint,
    Summit,
}

#[derive(uniffi::Record)]
pub struct NearbyPlace {
    pub osm: String,
    pub name: String,
    pub feature_class: String,
    pub class_label: Option<String>,
    pub distance_m: f64,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum SearchError {
    #[error("indice di ricerca: {detail}")]
    Index { detail: String },
}

impl From<stonemark_search::Error> for SearchError {
    fn from(error: stonemark_search::Error) -> Self {
        SearchError::Index {
            detail: error.to_string(),
        }
    }
}

struct HttpPieces(HttpSource);

impl PieceSource for HttpPieces {
    fn read(&self, start: u64, length: u64) -> Result<Vec<u8>, stonemark_search::Error> {
        self.0
            .read(ByteRange::new(start, length))
            .map_err(|error| stonemark_search::Error::Network(error.to_string()))
    }
}

#[derive(uniffi::Object)]
pub struct SearchEngine {
    searcher: Mutex<Searcher>,
}

#[uniffi::export]
impl SearchEngine {
    #[uniffi::constructor]
    pub fn new(
        paths: Vec<String>,
        national: Option<NationalIndexFile>,
    ) -> Result<Arc<Self>, SearchError> {
        let mut searcher = Searcher::open(&paths)?;
        if let Some(file) = national {
            let source = HttpPieces(HttpSource::new(&file.url));
            searcher = searcher.with_national(NationalIndex::new(
                Box::new(source),
                Some(PathBuf::from(file.cache_dir)),
            ));
        }
        Ok(Arc::new(Self {
            searcher: Mutex::new(searcher),
        }))
    }

    pub fn search(
        &self,
        text: String,
        near_lon: Option<f64>,
        near_lat: Option<f64>,
        limit: u32,
    ) -> Result<SearchResults, SearchError> {
        let searcher = self.searcher.lock().unwrap_or_else(PoisonError::into_inner);
        let results = searcher.search(&text, near_lon.zip(near_lat), limit as usize)?;
        Ok(SearchResults {
            hits: hits(&searcher, results),
            national: NationalSearch::NotUsed,
        })
    }

    pub fn search_all(
        &self,
        text: String,
        near_lon: Option<f64>,
        near_lat: Option<f64>,
        limit: u32,
    ) -> Result<SearchResults, SearchError> {
        let searcher = self.searcher.lock().unwrap_or_else(PoisonError::into_inner);
        let outcome = searcher.search_all(&text, near_lon.zip(near_lat), limit as usize)?;
        let national = match outcome.national {
            None => NationalSearch::NotUsed,
            Some(NationalStatus::Searched) => NationalSearch::Searched,
            Some(NationalStatus::NeedsMoreLetters) => NationalSearch::NeedsMoreLetters,
            Some(NationalStatus::Unavailable(reason)) => NationalSearch::Unavailable { reason },
        };
        Ok(SearchResults {
            hits: hits(&searcher, outcome.results),
            national,
        })
    }

    pub fn class_label(&self, class: String) -> Option<String> {
        let searcher = self.searcher.lock().unwrap_or_else(PoisonError::into_inner);
        searcher.describe_class(&class)
    }

    pub fn place_near(
        &self,
        lon: f64,
        lat: f64,
        role: PlaceRole,
    ) -> Result<Option<NearbyPlace>, SearchError> {
        let searcher = self.searcher.lock().unwrap_or_else(PoisonError::into_inner);
        let role = match role {
            PlaceRole::Endpoint => stonemark_search::Role::Endpoint,
            PlaceRole::Summit => stonemark_search::Role::Summit,
        };
        Ok(searcher.nearest(lon, lat, role)?.map(|nearby| NearbyPlace {
            class_label: searcher.class_label(&nearby.feature.class),
            osm: nearby.feature.osm,
            name: nearby.feature.name,
            feature_class: nearby.feature.class,
            distance_m: nearby.distance_m,
        }))
    }
}

fn hits(searcher: &Searcher, results: Vec<SearchResult>) -> Vec<SearchHit> {
    results
        .into_iter()
        .map(|result| SearchHit {
            class_label: searcher.class_label(&result.feature.class),
            osm: result.feature.osm,
            name: result.feature.name,
            layer: result.feature.layer,
            feature_class: result.feature.class,
            lon: result.feature.lon,
            lat: result.feature.lat,
            ele: result.feature.ele,
            similar: result.similar as u32,
            score: result.score.total,
        })
        .collect()
}
