use std::collections::{HashMap, HashSet};

use geo::MultiPolygon;

use super::source::RangeSource;
use crate::error::{Error, Result};
use crate::pmtiles::directory::{self, Entry, Lookup};
use crate::pmtiles::header::{HEADER_LENGTH, Header};
use crate::ranges::{self, ByteRange};
use crate::zone::coverage;

pub const MAX_GAP: u64 = 32 * 1024;
pub const MAX_REQUEST: u64 = 4 * 1024 * 1024;
const MAX_DIRECTORY_DEPTH: usize = 4;

#[derive(Debug)]
pub struct FilePlan {
    pub ranges: Vec<ByteRange>,
    pub pieces: Vec<ByteRange>,
    pub tiles: usize,
    pub tile_bytes: u64,
}

impl FilePlan {
    pub fn download_bytes(&self) -> u64 {
        self.ranges.iter().map(|range| range.len()).sum()
    }
}

pub fn plan(
    source: &impl RangeSource,
    zone: &MultiPolygon<f64>,
    min_zoom: u8,
    max_zoom: u8,
) -> Result<FilePlan> {
    let header_range = ByteRange::new(0, HEADER_LENGTH);
    let header = Header::parse(&source.read(header_range)?)?;
    let root = directory::parse(
        &source.read(header.root_directory)?,
        header.internal_compression,
    )?;

    let mut search = Search {
        source,
        header: &header,
        root: &root,
        leaves: HashMap::new(),
        needed: Vec::new(),
    };
    search
        .needed
        .extend([header_range, header.root_directory, header.metadata]);

    let (min_zoom, max_zoom) = (min_zoom.max(header.min_zoom), max_zoom.min(header.max_zoom));
    let mut ids: Vec<u64> = if min_zoom <= max_zoom {
        coverage::tiles(zone, min_zoom, max_zoom)
            .into_iter()
            .map(|tile| tile.id())
            .collect()
    } else {
        Vec::new()
    };
    ids.sort_unstable();

    let (mut tiles, mut tile_bytes, mut seen) = (0, 0, HashSet::new());
    for id in ids {
        if let Some(range) = search.locate(id)? {
            tiles += 1;
            if seen.insert(range) {
                tile_bytes += range.len();
                search.needed.push(range);
            }
        }
    }
    let pieces = search.needed.clone();
    Ok(FilePlan {
        ranges: ranges::merge(search.needed, MAX_GAP, MAX_REQUEST),
        pieces,
        tiles,
        tile_bytes,
    })
}

struct Search<'a, S: RangeSource> {
    source: &'a S,
    header: &'a Header,
    root: &'a [Entry],
    leaves: HashMap<u64, Vec<Entry>>,
    needed: Vec<ByteRange>,
}

impl<S: RangeSource> Search<'_, S> {
    fn locate(&mut self, tile_id: u64) -> Result<Option<ByteRange>> {
        let mut directory: Option<u64> = None;
        for _ in 0..MAX_DIRECTORY_DEPTH {
            let lookup = match directory {
                None => directory::find(self.root, tile_id),
                Some(start) => directory::find(&self.leaves[&start], tile_id),
            };
            match lookup {
                Lookup::Missing => return Ok(None),
                Lookup::Tile(range) => {
                    return Ok(Some(range.shifted(self.header.tile_data_offset)));
                }
                Lookup::Leaf(range) => {
                    let range = range.shifted(self.header.leaf_directories_offset);
                    if !self.leaves.contains_key(&range.start) {
                        let entries = directory::parse(
                            &self.source.read(range)?,
                            self.header.internal_compression,
                        )?;
                        self.leaves.insert(range.start, entries);
                        self.needed.push(range);
                    }
                    directory = Some(range.start);
                }
            }
        }
        Err(Error::Format("troppi livelli di indici".into()))
    }
}
