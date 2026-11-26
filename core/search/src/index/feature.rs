#[derive(Clone, Debug, PartialEq)]
pub struct Feature {
    pub osm: String,
    pub layer: String,
    pub class: String,
    pub name: String,
    pub other_names: Vec<String>,
    pub lon: f64,
    pub lat: f64,
    pub ele: Option<i64>,
    pub population: Option<i64>,
    pub weight: i64,
    pub importance: i64,
}

const NAME_PARTS: [&str; 2] = [" / ", " - "];

impl Feature {
    pub fn names(&self) -> Vec<&str> {
        let mut names = vec![self.name.as_str()];
        for separator in NAME_PARTS {
            if self.name.contains(separator) {
                names.extend(
                    self.name
                        .split(separator)
                        .map(str::trim)
                        .filter(|part| !part.is_empty()),
                );
            }
        }
        names.extend(self.other_names.iter().map(String::as_str));
        names
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn feature(name: &str, other_names: &[&str]) -> Feature {
        Feature {
            osm: "n1".into(),
            layer: "peak".into(),
            class: "peak".into(),
            name: name.into(),
            other_names: other_names.iter().map(|&name| name.to_owned()).collect(),
            lon: 0.0,
            lat: 0.0,
            ele: None,
            population: None,
            weight: 75,
            importance: 0,
        }
    }

    #[test]
    fn bilingual_names_are_split_into_their_parts() {
        let peak = feature("Mont Blanc / Monte Bianco", &["Mont Blanc"]);
        assert_eq!(
            peak.names(),
            [
                "Mont Blanc / Monte Bianco",
                "Mont Blanc",
                "Monte Bianco",
                "Mont Blanc"
            ]
        );
    }
}
