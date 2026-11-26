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
            Some(&position) => grouped[position].similar += 1,
            None => {
                positions.insert(key, grouped.len());
                grouped.push(result);
            }
        }
    }
    grouped
}
