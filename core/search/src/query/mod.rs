pub mod fts;
pub mod text;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Query {
    pub words: Vec<String>,
}

impl Query {
    pub fn parse(text: &str) -> Option<Query> {
        let words = text::words(text);
        (!words.is_empty()).then_some(Query { words })
    }

    pub fn fts(&self) -> String {
        fts::match_expression(&self.words)
    }
}
