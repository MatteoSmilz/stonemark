mod file;

use std::collections::{HashMap, HashSet};
use std::fs;
use std::path::PathBuf;
use std::sync::{Arc, Mutex};

use super::feature::Feature;
use crate::error::Result;
use crate::query::Query;
use file::{Directory, HEADER_LENGTH};

pub trait PieceSource: Send + Sync {
    fn read(&self, start: u64, length: u64) -> Result<Vec<u8>>;
}

const MIN_PREFIX: usize = 3;
pub const MAX_FETCH_BYTES: u64 = 600 * 1024;
const MEMORY_PIECES: usize = 64;

struct Loaded {
    directory: Directory,
    data_start: u64,
}

pub enum Lookup {
    Found(Vec<Feature>),
    NeedsMoreLetters,
}

pub struct NationalIndex {
    source: Box<dyn PieceSource>,
    cache_dir: Option<PathBuf>,
    loaded: Mutex<Option<Arc<Loaded>>>,
    pieces: Mutex<HashMap<String, Arc<Vec<Feature>>>>,
}

impl NationalIndex {
    pub fn new(source: Box<dyn PieceSource>, cache_dir: Option<PathBuf>) -> NationalIndex {
        NationalIndex {
            source,
            cache_dir,
            loaded: Mutex::new(None),
            pieces: Mutex::new(HashMap::new()),
        }
    }

    pub fn candidates(&self, query: &Query) -> Result<Lookup> {
        let loaded = self.load()?;
        let last = query.words.len().saturating_sub(1);
        let plan = query
            .words
            .iter()
            .enumerate()
            .filter_map(|(index, word)| shards_for(&loaded.directory, word, index < last))
            .min_by_key(|shards| total(shards));
        let Some(shards) = plan else {
            return Ok(Lookup::NeedsMoreLetters);
        };
        if total(&shards) > MAX_FETCH_BYTES {
            return Ok(Lookup::NeedsMoreLetters);
        }
        let mut seen = HashSet::new();
        let mut features = Vec::new();
        for (prefix, position) in shards {
            for feature in self.piece(&loaded, &prefix, position)?.iter() {
                if seen.insert(feature.osm.clone()) {
                    features.push(feature.clone());
                }
            }
        }
        Ok(Lookup::Found(features))
    }

    pub fn relative_importance(&self, feature: &Feature) -> f64 {
        let loaded = self.loaded.lock().expect("indice nazionale");
        match loaded
            .as_ref()
            .and_then(|it| it.directory.importance.get(&feature.layer))
        {
            Some(&(min, max)) if max > min => {
                (feature.importance - min) as f64 / (max - min) as f64
            }
            _ => 0.5,
        }
    }

    pub fn class_label(&self, class: &str) -> Option<String> {
        let loaded = self.loaded.lock().expect("indice nazionale");
        loaded.as_ref()?.directory.classes.get(class).cloned()
    }

    pub fn load_class_label(&self, class: &str) -> Option<String> {
        self.load().ok()?.directory.classes.get(class).cloned()
    }

    fn load(&self) -> Result<Arc<Loaded>> {
        let mut slot = self.loaded.lock().expect("indice nazionale");
        if let Some(loaded) = slot.as_ref() {
            return Ok(loaded.clone());
        }
        let cached = self.cache_dir.as_ref().map(|dir| dir.join("directory.gz"));
        let compressed = match cached.as_ref().and_then(|path| fs::read(path).ok()) {
            Some(bytes) => bytes,
            None => {
                let length = file::parse_header(&self.source.read(0, HEADER_LENGTH)?)?;
                let bytes = file::exact(self.source.read(HEADER_LENGTH, length)?, length)?;
                if let Some(path) = &cached {
                    file::save(path, &bytes);
                }
                bytes
            }
        };
        let loaded = Arc::new(Loaded {
            directory: file::directory(&compressed)?,
            data_start: HEADER_LENGTH + compressed.len() as u64,
        });
        *slot = Some(loaded.clone());
        Ok(loaded)
    }

    fn piece(
        &self,
        loaded: &Loaded,
        prefix: &str,
        (offset, length): (u64, u64),
    ) -> Result<Arc<Vec<Feature>>> {
        if let Some(piece) = self.pieces.lock().expect("pezzi").get(prefix) {
            return Ok(piece.clone());
        }
        let cached = self
            .cache_dir
            .as_ref()
            .map(|dir| dir.join(format!("{}.gz", file::hex(prefix))));
        let compressed = match cached
            .as_ref()
            .and_then(|path| fs::read(path).ok())
            .filter(|bytes| bytes.len() as u64 == length)
        {
            Some(bytes) => bytes,
            None => {
                let bytes = file::exact(
                    self.source.read(loaded.data_start + offset, length)?,
                    length,
                )?;
                if let Some(path) = &cached {
                    file::save(path, &bytes);
                }
                bytes
            }
        };
        let features = Arc::new(file::decode(&compressed)?);
        let mut pieces = self.pieces.lock().expect("pezzi");
        if pieces.len() >= MEMORY_PIECES {
            pieces.clear();
        }
        pieces.insert(prefix.to_owned(), features.clone());
        Ok(features)
    }
}

fn shards_for(
    directory: &Directory,
    word: &str,
    complete: bool,
) -> Option<Vec<(String, (u64, u64))>> {
    let chars: Vec<char> = word.chars().collect();
    if chars.len() < MIN_PREFIX {
        return None;
    }
    let mut found = Vec::new();
    for length in (MIN_PREFIX..=chars.len()).rev() {
        let prefix: String = chars[..length].iter().collect();
        if let Some(&position) = directory.shards.get(&prefix) {
            found.push((prefix, position));
            break;
        }
    }
    if !complete {
        for (prefix, &position) in &directory.shards {
            if prefix.chars().count() > chars.len() && prefix.starts_with(word) {
                found.push((prefix.clone(), position));
            }
        }
    }
    Some(found)
}

fn total(shards: &[(String, (u64, u64))]) -> u64 {
    shards.iter().map(|(_, (_, length))| length).sum()
}

#[cfg(test)]
pub(crate) mod tests {
    use std::io::Write;
    use std::sync::atomic::{AtomicUsize, Ordering};

    use flate2::Compression;
    use flate2::write::GzEncoder;
    use serde_json::{Value, json};

    use super::file::{FORMAT_VERSION, MAGIC};
    use super::*;

    fn gz(bytes: &[u8]) -> Vec<u8> {
        let mut encoder = GzEncoder::new(Vec::new(), Compression::default());
        encoder.write_all(bytes).unwrap();
        encoder.finish().unwrap()
    }

    pub(crate) fn row(osm: &str, name: &str, others: &[&str]) -> Value {
        json!([
            osm,
            "poi",
            "alpine_hut",
            name,
            others,
            9.4,
            45.9,
            1800,
            null,
            78,
            10
        ])
    }

    pub(crate) fn build(shards: &[(&str, Vec<Value>)]) -> Vec<u8> {
        let mut data = Vec::new();
        let mut positions = serde_json::Map::new();
        for (prefix, rows) in shards {
            let piece = gz(&serde_json::to_vec(rows).unwrap());
            positions.insert((*prefix).to_owned(), json!([data.len(), piece.len()]));
            data.extend(piece);
        }
        let directory = json!({
            "classes": {"alpine_hut": "Rifugio"},
            "importance": {"poi": [0, 20]},
            "shards": positions,
        });
        let directory = gz(&serde_json::to_vec(&directory).unwrap());
        let mut out = MAGIC.to_vec();
        out.extend(FORMAT_VERSION.to_le_bytes());
        out.extend((directory.len() as u64).to_le_bytes());
        out.extend(directory);
        out.extend(data);
        out
    }

    pub(crate) struct Memory {
        pub(crate) bytes: Vec<u8>,
        pub(crate) reads: Arc<AtomicUsize>,
    }

    impl PieceSource for Memory {
        fn read(&self, start: u64, length: u64) -> Result<Vec<u8>> {
            self.reads.fetch_add(1, Ordering::SeqCst);
            Ok(self.bytes[start as usize..(start + length) as usize].to_vec())
        }
    }

    fn index(shards: &[(&str, Vec<Value>)]) -> (NationalIndex, Arc<AtomicUsize>) {
        let reads = Arc::new(AtomicUsize::new(0));
        let source = Memory {
            bytes: build(shards),
            reads: reads.clone(),
        };
        (NationalIndex::new(Box::new(source), None), reads)
    }

    fn names(lookup: Lookup) -> Vec<String> {
        match lookup {
            Lookup::Found(features) => {
                let mut names: Vec<String> =
                    features.into_iter().map(|feature| feature.name).collect();
                names.sort();
                names
            }
            Lookup::NeedsMoreLetters => panic!("serve un'altra lettera"),
        }
    }

    #[test]
    fn an_unfinished_word_reads_every_piece_it_may_continue_into() {
        let (national, _) = index(&[
            ("bri", vec![]),
            ("bria", vec![row("n1", "Briançon", &[])]),
            ("brio", vec![row("n2", "Rifugio Brioschi", &[])]),
        ]);
        let found = names(national.candidates(&Query::parse("bri").unwrap()).unwrap());
        assert_eq!(found, ["Briançon", "Rifugio Brioschi"]);
    }

    #[test]
    fn a_finished_word_reads_only_its_own_piece() {
        let brioschi = row("n2", "Rifugio Brioschi", &[]);
        let mut huts: Vec<Value> = (10..40)
            .map(|id| row(&format!("n{id}"), &format!("Rifugio {id}"), &[]))
            .collect();
        huts.push(brioschi.clone());
        let (national, _) = index(&[
            ("bria", vec![row("n1", "Briançon", &[])]),
            ("brio", vec![brioschi]),
            ("rif", huts),
        ]);
        let found = names(
            national
                .candidates(&Query::parse("brioschi rif").unwrap())
                .unwrap(),
        );
        assert_eq!(found, ["Rifugio Brioschi"]);
    }

    #[test]
    fn typing_on_reads_nothing_new() {
        let (national, reads) = index(&[("brio", vec![row("n2", "Rifugio Brioschi", &[])])]);
        national.candidates(&Query::parse("brio").unwrap()).unwrap();
        let after_first = reads.load(Ordering::SeqCst);
        national
            .candidates(&Query::parse("briosc").unwrap())
            .unwrap();
        assert_eq!(after_first, 3);
        assert_eq!(reads.load(Ordering::SeqCst), after_first);
    }

    #[test]
    fn two_letters_are_not_enough() {
        let (national, _) = index(&[("mon", vec![row("n1", "Monte Rosa", &[])])]);
        assert!(matches!(
            national.candidates(&Query::parse("mo").unwrap()).unwrap(),
            Lookup::NeedsMoreLetters
        ));
    }
}
