use std::collections::HashMap;
use std::fs::File;
use std::os::unix::fs::FileExt;
use std::path::Path;

use crate::error::Result;
use crate::local::mirror::Mirror;
use crate::pmtiles::directory::{self, Entry, Lookup};
use crate::pmtiles::header::{HEADER_LENGTH, Header};
use crate::pmtiles::tile::Tile;
use crate::ranges::ByteRange;

enum Bytes {
    Mirror(Mirror),
    File { file: File, size: u64 },
}

impl Bytes {
    fn read(&self, range: ByteRange) -> Result<Option<Vec<u8>>> {
        match self {
            Bytes::Mirror(mirror) => mirror.read(range),
            Bytes::File { file, size } => {
                if range.start + range.len() > *size {
                    return Ok(None);
                }
                let mut bytes = vec![0; range.len() as usize];
                file.read_exact_at(&mut bytes, range.start)?;
                Ok(Some(bytes))
            }
        }
    }
}

pub struct TileFile {
    bytes: Bytes,
    header: Header,
    root: Vec<Entry>,
    leaves: HashMap<u64, Vec<Entry>>,
}

const MAX_DEPTH: usize = 4;

impl TileFile {
    pub fn mirror(path: &Path) -> Result<Option<TileFile>> {
        match Mirror::open_existing(path)? {
            Some(mirror) => Self::open(Bytes::Mirror(mirror)),
            None => Ok(None),
        }
    }

    pub fn file(path: &Path) -> Result<Option<TileFile>> {
        let file = File::open(path)?;
        let size = file.metadata()?.len();
        Self::open(Bytes::File { file, size })
    }

    fn open(bytes: Bytes) -> Result<Option<TileFile>> {
        let Some(head) = bytes.read(ByteRange::new(0, HEADER_LENGTH))? else {
            return Ok(None);
        };
        let header = Header::parse(&head)?;
        let Some(root) = bytes.read(header.root_directory)? else {
            return Ok(None);
        };
        let root = directory::parse(&root, header.internal_compression)?;
        Ok(Some(TileFile {
            bytes,
            header,
            root,
            leaves: HashMap::new(),
        }))
    }

    pub fn tile(&mut self, tile: Tile) -> Result<Option<Vec<u8>>> {
        let id = tile.id();
        let mut leaf: Option<u64> = None;
        for _ in 0..MAX_DEPTH {
            let entries = match leaf {
                None => &self.root,
                Some(start) => &self.leaves[&start],
            };
            match directory::find(entries, id) {
                Lookup::Missing => return Ok(None),
                Lookup::Tile(range) => {
                    let start = self.header.tile_data_offset + range.start;
                    return self.bytes.read(ByteRange::new(start, range.len()));
                }
                Lookup::Leaf(range) => {
                    let start = self.header.leaf_directories_offset + range.start;
                    if !self.leaves.contains_key(&start) {
                        let Some(data) = self.bytes.read(ByteRange::new(start, range.len()))?
                        else {
                            return Ok(None);
                        };
                        let entries = directory::parse(&data, self.header.internal_compression)?;
                        self.leaves.insert(start, entries);
                    }
                    leaf = Some(start);
                }
            }
        }
        Ok(None)
    }
}
