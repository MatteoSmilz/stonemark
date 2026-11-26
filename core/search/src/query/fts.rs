pub fn match_expression(words: &[String]) -> String {
    let Some((last, others)) = words.split_last() else {
        return String::new();
    };
    let mut parts: Vec<String> = others.iter().map(|word| quoted(word)).collect();
    parts.push(format!("{}*", quoted(last)));
    parts.join(" ")
}

fn quoted(word: &str) -> String {
    format!("\"{}\"", word.replace('"', "\"\""))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_last_word_is_a_prefix() {
        let words = ["monte".to_owned(), "bia".to_owned()];
        assert_eq!(match_expression(&words), r#""monte" "bia"*"#);
    }
}
