use std::fs::{self, File, OpenOptions};
use std::os::unix::fs::FileExt;
use std::path::{Path, PathBuf};

use crate::download::source::RangeSource;
use crate::error::{Error, Result};
use crate::local::punch::punch_hole;
use crate::ranges::{ByteRange, RangeSet};

const REBUILD_CHUNK: usize = 4 * 1024 * 1024;

pub struct Mirror {
    path: PathBuf,
    data: File,
    size: u64,
    index_path: PathBuf,
    present: RangeSet,
}

impl Mirror {
    pub fn open(path: &Path, size: u64) -> Result<Mirror> {
        if let Some(parent) = path.parent() {
            fs::create_dir_all(parent)?;
        }
        let data = OpenOptions::new()
            .read(true)
            .write(true)
            .create(true)
            .truncate(false)
            .open(path)?;
        match data.metadata()?.len() {
            0 => data.set_len(size)?,
            current if current != size => {
                return Err(Error::Format(format!(
                    "{} è di {current} byte, il file online di {size}",
                    path.display()
                )));
            }
            _ => {}
        }
        let index_path = index_path(path);
        let present = load_index(&index_path);
        Ok(Mirror {
            path: path.to_path_buf(),
            data,
            size,
            index_path,
            present,
        })
    }

    pub fn open_existing(path: &Path) -> Result<Option<Mirror>> {
        if !path.exists() {
            return Ok(None);
        }
        let data = File::open(path)?;
        let size = data.metadata()?.len();
        let index_path = index_path(path);
        let present = load_index(&index_path);
        Ok(Some(Mirror {
            path: path.to_path_buf(),
            data,
            size,
            index_path,
            present,
        }))
    }

    pub fn size(&self) -> u64 {
        self.size
    }

    pub fn write(&mut self, range: ByteRange, bytes: &[u8]) -> Result<()> {
        if range.end > self.size || bytes.len() as u64 != range.len() {
            return Err(Error::Format(format!(
                "pezzo {range:?} non valido per questo file"
            )));
        }
        self.data.write_all_at(bytes, range.start)?;
        self.data.sync_data()?;
        self.present.insert(range);
        self.save_index()
    }

    pub fn read(&self, range: ByteRange) -> Result<Option<Vec<u8>>> {
        if !self.present.contains(range) {
            return Ok(None);
        }
        let mut bytes = vec![0; range.len() as usize];
        self.data.read_exact_at(&mut bytes, range.start)?;
        Ok(Some(bytes))
    }

    pub fn present(&self) -> &RangeSet {
        &self.present
    }

    fn save_index(&self) -> Result<()> {
        let temporary = PathBuf::from(format!("{}.tmp", self.index_path.display()));
        fs::write(&temporary, self.present.to_text())?;
        fs::rename(&temporary, &self.index_path)?;
        Ok(())
    }

    pub fn open_for_update(path: &Path) -> Result<Option<Mirror>> {
        if !path.exists() {
            return Ok(None);
        }
        let size = fs::metadata(path)?.len();
        Mirror::open(path, size).map(Some)
    }

    pub fn keep_only(&mut self, keep: &RangeSet) -> Result<Vec<ByteRange>> {
        let removed = self.present.difference(keep);
        if removed.is_empty() {
            return Ok(removed);
        }
        self.present = self.present.intersection(keep);
        self.save_index()?;
        for range in &removed {
            if !punch_hole(&self.data, *range)? {
                self.rebuild()?;
                break;
            }
        }
        Ok(removed)
    }

    fn rebuild(&mut self) -> Result<()> {
        let temporary = PathBuf::from(format!("{}.rebuild", self.path.display()));
        let copy = OpenOptions::new()
            .read(true)
            .write(true)
            .create(true)
            .truncate(true)
            .open(&temporary)?;
        copy.set_len(self.size)?;
        let mut buffer = vec![0u8; REBUILD_CHUNK];
        for range in self.present.iter() {
            let mut position = range.start;
            while position < range.end {
                let length = (range.end - position).min(REBUILD_CHUNK as u64) as usize;
                self.data.read_exact_at(&mut buffer[..length], position)?;
                copy.write_all_at(&buffer[..length], position)?;
                position += length as u64;
            }
        }
        copy.sync_all()?;
        fs::rename(&temporary, &self.path)?;
        self.data = copy;
        Ok(())
    }
}

fn index_path(path: &Path) -> PathBuf {
    PathBuf::from(format!("{}.ranges", path.display()))
}

fn load_index(index_path: &Path) -> RangeSet {
    fs::read_to_string(index_path)
        .ok()
        .and_then(|text| RangeSet::from_text(&text))
        .unwrap_or_default()
}

impl RangeSource for Mirror {
    fn read(&self, range: ByteRange) -> Result<Vec<u8>> {
        Mirror::read(self, range)?.ok_or_else(|| {
            Error::Format(format!(
                "byte {}-{} mancanti nella copia locale",
                range.start, range.end
            ))
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temporary_dir(name: &str) -> PathBuf {
        let dir =
            std::env::temp_dir().join(format!("stonemark-mirror-{name}-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        dir
    }

    #[test]
    fn written_ranges_are_read_back_after_reopening() {
        let path = temporary_dir("reopen").join("osm.pmtiles");
        let mut mirror = Mirror::open(&path, 1000).unwrap();
        mirror.write(ByteRange::new(100, 3), b"abc").unwrap();
        drop(mirror);

        let mirror = Mirror::open(&path, 1000).unwrap();
        assert_eq!(
            mirror.read(ByteRange::new(100, 3)).unwrap(),
            Some(b"abc".to_vec())
        );
        assert_eq!(mirror.read(ByteRange::new(100, 4)).unwrap(), None);
        assert_eq!(fs::metadata(&path).unwrap().len(), 1000);
    }

    #[test]
    fn a_copy_of_a_different_size_is_rejected() {
        let path = temporary_dir("size").join("osm.pmtiles");
        Mirror::open(&path, 1000).unwrap();
        assert!(Mirror::open(&path, 2000).is_err());
    }

    #[test]
    fn a_copy_read_as_a_source_gives_present_bytes_and_refuses_missing_ones() {
        let dir = temporary_dir("source");
        let path = dir.join("osm.pmtiles");
        let mut mirror = Mirror::open(&path, 100).unwrap();
        mirror
            .write(ByteRange::new(10, 5), &[1, 2, 3, 4, 5])
            .unwrap();

        let source: &dyn RangeSource = &mirror;
        assert_eq!(source.read(ByteRange::new(10, 5)).unwrap(), [1, 2, 3, 4, 5]);
        assert!(source.read(ByteRange::new(20, 5)).is_err());
    }
}
