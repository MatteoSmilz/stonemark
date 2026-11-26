use std::sync::{Arc, Mutex, PoisonError};

use stonemark_search::Searcher;

#[derive(uniffi::Record)]
pub struct SearchHit {
    pub name: String,
    pub layer: String,
    pub feature_class: String,
    pub lon: f64,
    pub lat: f64,
    pub ele: Option<i64>,
    pub similar: u32,
    pub score: f64,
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

#[derive(uniffi::Object)]
pub struct SearchEngine {
    searcher: Mutex<Searcher>,
}

#[uniffi::export]
impl SearchEngine {
    #[uniffi::constructor]
    pub fn new(paths: Vec<String>) -> Result<Arc<Self>, SearchError> {
        Ok(Arc::new(Self {
            searcher: Mutex::new(Searcher::open(&paths)?),
        }))
    }

    pub fn search(
        &self,
        text: String,
        near_lon: Option<f64>,
        near_lat: Option<f64>,
        limit: u32,
    ) -> Result<Vec<SearchHit>, SearchError> {
        let near = near_lon.zip(near_lat);
        let searcher = self.searcher.lock().unwrap_or_else(PoisonError::into_inner);
        let results = searcher.search(&text, near, limit as usize)?;
        Ok(results
            .into_iter()
            .map(|result| SearchHit {
                name: result.feature.name,
                layer: result.feature.layer,
                feature_class: result.feature.class,
                lon: result.feature.lon,
                lat: result.feature.lat,
                ele: result.feature.ele,
                similar: result.similar as u32,
                score: result.score.total,
            })
            .collect())
    }
}
