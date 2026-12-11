use std::collections::HashMap;

use super::SearchResult;
use crate::query::text;

pub fn group(results: Vec<SearchResult>) -> Vec<SearchResult> {
    let mut positions: HashMap<(String, String), usize> = HashMap::new();
    let mut grouped: Vec<SearchResult> = Vec::new();
    for result in results {
        let key = (
            text::fold(&result.feature.name),
            result.feature.class.clone(),
        );
        match positions.get(&key) {
            Some(&position) => {
                let shown = &mut grouped[position];
                let similar = shown.similar + 1;
                // score.distance cresce quando la distanza diminuisce
                if result.score.distance > shown.score.distance {
                    *shown = SearchResult { similar, ..result };
                } else {
                    shown.similar = similar;
                }
            }
            None => {
                positions.insert(key, grouped.len());
                grouped.push(result);
            }
        }
    }
    grouped
}
