use crate::query::text;

pub fn name_score(names: &[&str], query: &[String]) -> f64 {
    names
        .iter()
        .map(|name| variant_score(&text::words(name), query))
        .fold(0.0, f64::max)
}

fn variant_score(variant: &[String], query: &[String]) -> f64 {
    if variant.is_empty() || query.is_empty() {
        return 0.0;
    }
    let last = query.len() - 1;
    let quality = |word: &str, index: usize| -> Option<f64> {
        if word == query[index] {
            Some(1.0)
        } else if index == last && word.starts_with(&query[index]) {
            Some(query[index].chars().count() as f64 / word.chars().count() as f64)
        } else {
            None
        }
    };
    let mut completion = 1.0f64;
    for index in 0..query.len() {
        let Some(best) = variant
            .iter()
            .filter_map(|word| quality(word, index))
            .reduce(f64::max)
        else {
            return 0.0;
        };
        completion = completion.min(best);
    }
    let starts = variant.len() >= query.len()
        && (0..query.len()).all(|index| quality(&variant[index], index).is_some());
    let coverage = (query.len() as f64 / variant.len() as f64).min(1.0);
    let base = match (starts, variant.len() == query.len()) {
        (true, true) => 0.9,
        (true, false) => 0.7 + 0.1 * coverage,
        _ => 0.45 + 0.1 * coverage,
    };
    base + 0.1 * completion
}

#[cfg(test)]
mod tests {
    use super::*;

    fn score(names: &[&str], query: &str) -> f64 {
        name_score(names, &text::words(query))
    }

    #[test]
    fn an_exact_part_of_a_bilingual_name_wins() {
        let exact = score(
            &["Mont Blanc / Monte Bianco", "Mont Blanc", "Monte Bianco"],
            "monte bianco",
        );
        let starts = score(&["Monte Bianco di Courmayeur"], "monte bianco");
        let contains = score(&["Rifugio Monte Bianco"], "monte bianco");
        assert_eq!(exact, 1.0);
        assert!(
            exact > starts && starts > contains,
            "{exact} {starts} {contains}"
        );
    }

    #[test]
    fn the_last_word_can_be_unfinished() {
        assert!(score(&["Grivola"], "griv") > 0.0);
        assert_eq!(score(&["Grivola"], "griv x"), 0.0);
    }

    #[test]
    fn a_shorter_completion_of_the_last_word_comes_first() {
        assert!(score(&["Grivola"], "griv") > score(&["Grivoletta"], "griv"));
        assert_eq!(score(&["Grivola"], "grivola"), 1.0);
    }
}
