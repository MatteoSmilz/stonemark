use std::collections::HashMap;
use std::sync::Mutex;

use geo::{ChamberlainDuquetteArea, Intersects, MultiPolygon};

use crate::download::plan;
use crate::download::source::RangeSource;
use crate::download::zone_download::MIN_ZOOM;
use crate::error::Result;
use crate::ranges::{ByteRange, RangeSet};

#[derive(Debug, Default, Clone, Copy, PartialEq, Eq)]
pub struct Estimate {
    pub total: u64,
    pub download: u64,
    pub tiles: usize,
}

impl std::ops::AddAssign for Estimate {
    fn add_assign(&mut self, other: Estimate) {
        self.total += other.total;
        self.download += other.download;
        self.tiles += other.tiles;
    }
}

pub fn estimate(
    source: &impl RangeSource,
    zone: &MultiPolygon<f64>,
    max_zoom: u8,
    present: Option<&RangeSet>,
) -> Result<Estimate> {
    let planned = plan::plan(source, zone, MIN_ZOOM, max_zoom)?;
    let total = planned.ranges.iter().map(|range| range.len()).sum();
    let download = match present {
        Some(present) => planned
            .ranges
            .iter()
            .flat_map(|range| present.missing(*range))
            .map(|range| range.len())
            .sum(),
        None => total,
    };
    Ok(Estimate {
        total,
        download,
        tiles: planned.tiles,
    })
}

#[derive(Default)]
pub struct ReadCache {
    entries: Mutex<HashMap<(String, ByteRange), Vec<u8>>>,
}

pub struct CachedSource<'a, S> {
    url: String,
    inner: S,
    cache: &'a ReadCache,
}

impl<'a, S: RangeSource> CachedSource<'a, S> {
    pub fn new(url: &str, inner: S, cache: &'a ReadCache) -> Self {
        Self {
            url: url.to_owned(),
            inner,
            cache,
        }
    }
}

impl<S: RangeSource> RangeSource for CachedSource<'_, S> {
    fn read(&self, range: ByteRange) -> Result<Vec<u8>> {
        let key = (self.url.clone(), range);
        if let Some(bytes) = self
            .cache
            .entries
            .lock()
            .expect("memoria degli indici")
            .get(&key)
        {
            return Ok(bytes.clone());
        }
        let bytes = self.inner.read(range)?;
        self.cache
            .entries
            .lock()
            .expect("memoria degli indici")
            .insert(key, bytes.clone());
        Ok(bytes)
    }
}

pub fn area_km2(zone: &MultiPolygon<f64>) -> f64 {
    zone.chamberlain_duquette_unsigned_area() / 1_000_000.0
}

pub fn touching<'a>(
    zone: &MultiPolygon<f64>,
    candidates: &'a [(String, MultiPolygon<f64>)],
) -> Vec<&'a str> {
    candidates
        .iter()
        .filter(|(_, boundary)| boundary.intersects(zone))
        .map(|(id, _)| id.as_str())
        .collect()
}

#[cfg(test)]
mod tests {
    use std::cell::Cell;
    use std::fs;
    use std::path::PathBuf;

    use geo::polygon;

    use super::*;
    use crate::local::mirror::Mirror;
    use crate::pmtiles::testing;
    use crate::zone::coverage;

    fn square(west: f64, south: f64, east: f64, north: f64) -> MultiPolygon<f64> {
        MultiPolygon(vec![polygon![
            (x: west, y: south), (x: east, y: south), (x: east, y: north), (x: west, y: north),
        ]])
    }

    struct Online {
        bytes: Vec<u8>,
        reads: Cell<usize>,
    }

    impl RangeSource for Online {
        fn read(&self, range: ByteRange) -> Result<Vec<u8>> {
            self.reads.set(self.reads.get() + 1);
            Ok(self.bytes[range.start as usize..range.end as usize].to_vec())
        }
    }

    const A: (f64, f64, f64, f64) = (7.30, 45.72, 7.34, 45.76);
    const B: (f64, f64, f64, f64) = (7.70, 45.72, 7.74, 45.76);

    fn online(name: &str) -> (PathBuf, Online) {
        let dir =
            std::env::temp_dir().join(format!("stonemark-estimate-{name}-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        let mut tiles = coverage::tiles(&square(A.0, A.1, A.2, A.3), 8, 10);
        tiles.extend(coverage::tiles(&square(B.0, B.1, B.2, B.3), 8, 10));
        tiles.sort_by_key(|tile| tile.id());
        tiles.dedup();
        let content: Vec<_> = tiles
            .iter()
            .map(|tile| (*tile, vec![(tile.id() % 251) as u8; 1000]))
            .collect();
        let bytes = testing::write(&dir.join("online.pmtiles"), &content);
        (
            dir,
            Online {
                bytes,
                reads: Cell::new(0),
            },
        )
    }

    #[test]
    fn pieces_already_on_the_phone_are_not_counted_to_download() {
        let (dir, online) = online("present");
        let a = square(A.0, A.1, A.2, A.3);
        let b = square(B.0, B.1, B.2, B.3);

        let mut mirror =
            Mirror::open(&dir.join("copy.pmtiles"), online.bytes.len() as u64).unwrap();
        for range in plan::plan(&online, &a, 0, 10).unwrap().ranges {
            mirror.write(range, &online.read(range).unwrap()).unwrap();
        }

        let nothing = estimate(&online, &b, 10, None).unwrap();
        let with_a = estimate(&online, &b, 10, Some(mirror.present())).unwrap();
        assert_eq!(nothing.download, nothing.total);
        assert_eq!(with_a.total, nothing.total);
        assert!(with_a.download < with_a.total);

        let only_a = estimate(&online, &a, 10, Some(mirror.present())).unwrap();
        assert_eq!(only_a.download, 0);
    }

    #[test]
    fn a_second_estimate_reads_nothing_new() {
        let (_, online) = online("cache");
        let cache = ReadCache::default();
        let source = CachedSource::new("online", online, &cache);
        let zone = square(A.0, A.1, A.2, A.3);

        estimate(&source, &zone, 10, None).unwrap();
        let after_first = source.inner.reads.get();
        estimate(&source, &zone, 10, None).unwrap();
        assert!(after_first > 0);
        assert_eq!(source.inner.reads.get(), after_first);
    }

    #[test]
    fn a_square_of_ten_kilometres_is_about_a_hundred_square_kilometres() {
        // Un grado di latitudine è circa 111 km; a 45° un grado di longitudine è circa 79 km.
        let zone = square(7.0, 45.0, 7.0 + 10.0 / 79.0, 45.0 + 10.0 / 111.0);
        assert!((area_km2(&zone) - 100.0).abs() < 2.0);
    }

    #[test]
    fn only_the_regions_the_area_touches_are_chosen() {
        let regions = vec![
            ("west".to_owned(), square(7.0, 45.0, 7.5, 46.0)),
            ("east".to_owned(), square(7.5, 45.0, 8.0, 46.0)),
            ("far".to_owned(), square(12.0, 42.0, 13.0, 43.0)),
        ];
        assert_eq!(
            touching(&square(7.4, 45.5, 7.6, 45.6), &regions),
            ["west", "east"]
        );
        assert_eq!(touching(&square(7.1, 45.5, 7.2, 45.6), &regions), ["west"]);
    }
}
