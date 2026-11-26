use unicode_normalization::UnicodeNormalization;
use unicode_normalization::char::is_combining_mark;

pub fn fold(text: &str) -> String {
    text.nfd()
        .filter(|c| !is_combining_mark(*c))
        .flat_map(char::to_lowercase)
        .collect()
}

pub fn words(text: &str) -> Vec<String> {
    fold(text)
        .split(|c: char| !c.is_alphanumeric())
        .filter(|word| !word.is_empty())
        .map(str::to_owned)
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn accents_and_capitals_are_removed() {
        assert_eq!(fold("Château Gruyère"), "chateau gruyere");
    }

    #[test]
    fn hyphens_apostrophes_and_slashes_separate_words() {
        assert_eq!(
            words("Gressoney-Saint-Jean"),
            ["gressoney", "saint", "jean"]
        );
        assert_eq!(
            words("Valle d'Aosta / Vallée d'Aoste"),
            ["valle", "d", "aosta", "vallee", "d", "aoste"]
        );
    }
}
