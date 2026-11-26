pub mod grouping;
pub mod name_match;
pub mod score;

use crate::index::Feature;
use score::Score;

#[derive(Clone, Debug)]
pub struct SearchResult {
    pub feature: Feature,
    pub score: Score,
    pub similar: usize,
}
