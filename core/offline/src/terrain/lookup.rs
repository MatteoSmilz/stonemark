use std::collections::{HashMap, VecDeque};
use std::f64::consts::PI;
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::Arc;

use super::decode::{self, TILE_SIZE};
use super::source::TileFile;
use crate::pmtiles::tile::Tile;

const FILE: &str = "elevation.pmtiles";

const ZOOMS: [u8; 2] = [13, 12];

const CACHED_TILES: usize = 24;

type Heights = Arc<Vec<f32>>;

enum Sources {
    Offline(PathBuf),
    Files(Vec<PathBuf>),
}

pub struct Terrain {
    sources: Sources,
    files: Vec<TileFile>,
    cache: HashMap<Tile, Option<Heights>>,
    order: VecDeque<Tile>,
}

impl Terrain {
    pub fn offline(offline_root: &Path) -> Terrain {
        Self::with(Sources::Offline(offline_root.to_path_buf()))
    }

    pub fn files(paths: &[PathBuf]) -> Terrain {
        Self::with(Sources::Files(paths.to_vec()))
    }

    fn with(sources: Sources) -> Terrain {
        let mut terrain = Terrain {
            sources,
            files: Vec::new(),
            cache: HashMap::new(),
            order: VecDeque::new(),
        };
        terrain.reload();
        terrain
    }

    pub fn reload(&mut self) {
        self.files = match &self.sources {
            Sources::Offline(root) => versions(root)
                .iter()
                .filter_map(|path| TileFile::mirror(path).ok().flatten())
                .collect(),
            Sources::Files(paths) => paths
                .iter()
                .filter_map(|path| TileFile::file(path).ok().flatten())
                .collect(),
        };
        self.cache.retain(|_, heights| heights.is_some());
        let cache = &self.cache;
        self.order.retain(|tile| cache.contains_key(tile));
    }

    pub fn elevation(&mut self, lat: f64, lon: f64) -> Option<f64> {
        ZOOMS
            .into_iter()
            .find_map(|zoom| self.at_zoom(zoom, lat, lon))
    }

    fn at_zoom(&mut self, zoom: u8, lat: f64, lon: f64) -> Option<f64> {
        let (u, v) = pixel_position(zoom, lat, lon);
        let (i0, j0) = (u.floor() as i64, v.floor() as i64);
        let (fu, fv) = (u - i0 as f64, v - j0 as f64);
        let corners = [
            (i0, j0, (1.0 - fu) * (1.0 - fv)),
            (i0 + 1, j0, fu * (1.0 - fv)),
            (i0, j0 + 1, (1.0 - fu) * fv),
            (i0 + 1, j0 + 1, fu * fv),
        ];
        let values = corners.map(|(i, j, _)| self.pixel(zoom, i, j));
        if values.iter().all(Option::is_some) {
            return Some(
                corners
                    .iter()
                    .zip(values)
                    .map(|((_, _, weight), value)| weight * value.unwrap_or_default())
                    .sum(),
            );
        }
        corners
            .iter()
            .zip(values)
            .filter_map(|((_, _, weight), value)| value.map(|value| (*weight, value)))
            .max_by(|a, b| a.0.total_cmp(&b.0))
            .map(|(_, value)| value)
    }

    fn pixel(&mut self, zoom: u8, i: i64, j: i64) -> Option<f64> {
        let side = TILE_SIZE as i64;
        let pixels = side << zoom;
        if i < 0 || j < 0 || i >= pixels || j >= pixels {
            return None;
        }
        let tile = Tile::new(zoom, (i / side) as u32, (j / side) as u32);
        let heights = self.heights(tile)?;
        let height = heights[((j % side) * side + (i % side)) as usize];
        (!height.is_nan()).then_some(f64::from(height))
    }

    fn heights(&mut self, tile: Tile) -> Option<Heights> {
        if let Some(cached) = self.cache.get(&tile) {
            return cached.clone();
        }
        let found = self
            .files
            .iter_mut()
            .find_map(|file| file.tile(tile).ok().flatten())
            .and_then(|bytes| decode::heights(&bytes).ok())
            .map(Arc::new);
        if self.order.len() >= CACHED_TILES
            && let Some(oldest) = self.order.pop_front()
        {
            self.cache.remove(&oldest);
        }
        self.cache.insert(tile, found.clone());
        self.order.push_back(tile);
        found
    }
}

fn pixel_position(zoom: u8, lat: f64, lon: f64) -> (f64, f64) {
    let pixels = (TILE_SIZE as f64) * f64::from(1u32 << zoom);
    let x = (lon + 180.0) / 360.0 * pixels;
    let y = (1.0 - lat.to_radians().tan().asinh() / PI) / 2.0 * pixels;
    (x - 0.5, y - 0.5)
}

fn versions(offline_root: &Path) -> Vec<PathBuf> {
    let Ok(entries) = fs::read_dir(offline_root) else {
        return Vec::new();
    };
    let mut paths: Vec<PathBuf> = entries
        .filter_map(|entry| entry.ok().map(|e| e.path()))
        .filter(|path| path.is_dir())
        .map(|path| path.join(FILE))
        .filter(|path| path.exists())
        .collect();
    paths.sort();
    paths.reverse();
    paths
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::local::mirror::Mirror;
    use crate::pmtiles::testing;

    const ZOOM: u8 = 13;
    const X: u32 = 4262;
    const Y: u32 = 2922;

    fn height_at(i: usize, j: usize) -> f64 {
        1000.0 + 0.5 * i as f64 + 2.0 * j as f64
    }

    fn webp(height: impl Fn(usize, usize) -> Option<f64>) -> Vec<u8> {
        let mut rgb = Vec::with_capacity(TILE_SIZE * TILE_SIZE * 3);
        for j in 0..TILE_SIZE {
            for i in 0..TILE_SIZE {
                let value = height(i, j).map_or(0, |h| ((h + 10000.0) * 10.0).round() as u32);
                rgb.extend([(value >> 16) as u8, (value >> 8) as u8, value as u8]);
            }
        }
        let mut out = Vec::new();
        let side = TILE_SIZE as u32;
        image_webp::WebPEncoder::new(&mut out)
            .encode(&rgb, side, side, image_webp::ColorType::Rgb8)
            .unwrap();
        out
    }

    fn directory(test: &str) -> PathBuf {
        let dir =
            std::env::temp_dir().join(format!("stonemark-terrain-{test}-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(&dir).unwrap();
        dir
    }

    fn terrain(test: &str, tile: Vec<u8>) -> Terrain {
        let path = directory(test).join(FILE);
        testing::write(&path, &[(Tile::new(ZOOM, X, Y), tile)]);
        Terrain::files(&[path])
    }

    fn position(i: f64, j: f64) -> (f64, f64) {
        let pixels = (TILE_SIZE as f64) * f64::from(1u32 << ZOOM);
        let x = (f64::from(X) * TILE_SIZE as f64 + i) / pixels;
        let y = (f64::from(Y) * TILE_SIZE as f64 + j) / pixels;
        let lat = (PI * (1.0 - 2.0 * y)).sinh().atan().to_degrees();
        (lat, x * 360.0 - 180.0)
    }

    #[test]
    fn the_center_of_a_pixel_gives_its_height() {
        let mut terrain = terrain("center", webp(|i, j| Some(height_at(i, j))));
        let (lat, lon) = position(10.5, 20.5);
        let height = terrain.elevation(lat, lon).unwrap();
        assert!((height - height_at(10, 20)).abs() < 0.11, "{height}");
    }

    #[test]
    fn between_two_pixels_the_height_is_interpolated() {
        let mut terrain = terrain("between", webp(|i, j| Some(height_at(i, j))));
        let (lat, lon) = position(11.0, 20.5);
        let expected = (height_at(10, 20) + height_at(11, 20)) / 2.0;
        let height = terrain.elevation(lat, lon).unwrap();
        assert!((height - expected).abs() < 0.11, "{height}");
    }

    #[test]
    fn a_missing_pixel_falls_back_to_the_nearest_valid_one() {
        let mut terrain = terrain("missing", webp(|i, j| (i != 11).then(|| height_at(i, j))));
        let (lat, lon) = position(10.9, 20.5);
        let height = terrain.elevation(lat, lon).unwrap();
        assert!((height - height_at(10, 20)).abs() < 0.11, "{height}");
    }

    #[test]
    fn no_data_and_no_tile_mean_no_height() {
        let mut empty = terrain("empty", webp(|_, _| None));
        let (lat, lon) = position(10.5, 20.5);
        assert_eq!(empty.elevation(lat, lon), None);
        assert_eq!(empty.elevation(41.9, 12.5), None);
    }

    #[test]
    fn a_partial_copy_without_the_bytes_has_no_height() {
        let root = directory("partial");
        let version = root.join("2026-12-19-abc");
        fs::create_dir_all(&version).unwrap();
        let bytes = testing::write(
            &root.join("full.pmtiles"),
            &[(Tile::new(ZOOM, X, Y), webp(|i, j| Some(height_at(i, j))))],
        );
        Mirror::open(&version.join(FILE), bytes.len() as u64).unwrap();
        let mut terrain = Terrain::offline(&root);
        let (lat, lon) = position(10.5, 20.5);
        assert_eq!(terrain.elevation(lat, lon), None);
    }

    #[test]
    fn the_italy_file_if_present() {
        let path = Path::new(env!("CARGO_MANIFEST_DIR"))
            .join("../../tiles/build/italia")
            .join(FILE);
        if !path.exists() {
            return;
        }
        let mut terrain = Terrain::files(&[path]);
        let summit = terrain.elevation(45.5174, 7.2665).unwrap();
        println!("Gran Paradiso (coordinate approssimate): {summit:.1} m");
        assert!((3800.0..4100.0).contains(&summit), "{summit}");
        assert_eq!(terrain.elevation(43.0, 10.0), None, "in mare non c'è quota");
    }
}
