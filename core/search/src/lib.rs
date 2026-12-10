pub mod error;
pub mod index;
pub mod query;
pub mod ranking;
pub mod searcher;

pub use error::{Error, Result};
pub use ranking::SearchResult;
pub use searcher::{NationalStatus, SearchOutcome, Searcher};
