use std::collections::HashMap;
use std::path::PathBuf;

use crate::error::{Error, Result};
use crate::mirror::Mirror;
use crate::ranges::ByteRange;

pub struct Store {
    directory: PathBuf,
    mirrors: HashMap<String, Option<Mirror>>,
}

pub struct LocalBytes {
    pub bytes: Vec<u8>,
    pub file_size: u64,
}

impl Store {
    pub fn new(directory: impl Into<PathBuf>) -> Store {
        Store {
            directory: directory.into(),
            mirrors: HashMap::new(),
        }
    }

    pub fn read(&mut self, file_name: &str, range: ByteRange) -> Result<Option<LocalBytes>> {
        if file_name.contains('/') || file_name.contains("..") {
            return Err(Error::Format(format!(
                "nome di file non valido: {file_name}"
            )));
        }
        if !self.mirrors.contains_key(file_name) {
            let mirror = Mirror::open_existing(&self.directory.join(file_name))?;
            self.mirrors.insert(file_name.to_owned(), mirror);
        }
        let Some(mirror) = &self.mirrors[file_name] else {
            return Ok(None);
        };
        Ok(mirror.read(range)?.map(|bytes| LocalBytes {
            bytes,
            file_size: mirror.size(),
        }))
    }

    pub fn reload(&mut self) {
        self.mirrors.clear();
    }
}

#[cfg(test)]
mod tests {
    use std::fs;

    use super::*;

    #[test]
    fn present_ranges_are_read_and_new_ones_appear_after_reload() {
        let dir = std::env::temp_dir().join(format!("stonemark-store-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        let mut store = Store::new(&dir);
        assert!(
            store
                .read("osm.pmtiles", ByteRange::new(0, 3))
                .unwrap()
                .is_none()
        );

        let mut mirror = Mirror::open(&dir.join("osm.pmtiles"), 100).unwrap();
        mirror.write(ByteRange::new(0, 3), b"abc").unwrap();
        assert!(
            store
                .read("osm.pmtiles", ByteRange::new(0, 3))
                .unwrap()
                .is_none()
        );

        store.reload();
        let local = store
            .read("osm.pmtiles", ByteRange::new(0, 3))
            .unwrap()
            .unwrap();
        assert_eq!(
            (local.bytes.as_slice(), local.file_size),
            (&b"abc"[..], 100)
        );
    }

    #[test]
    fn names_outside_the_directory_are_refused() {
        let mut store = Store::new(std::env::temp_dir());
        assert!(store.read("../segreto", ByteRange::new(0, 1)).is_err());
    }
}
