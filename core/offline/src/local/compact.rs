use std::collections::BTreeSet;
use std::fs;
use std::os::unix::fs::MetadataExt;
use std::path::{Path, PathBuf};

use geo::MultiPolygon;

use crate::download::plan;
use crate::download::zone_download::{MAX_ZOOM, MIN_ZOOM};
use crate::error::{Error, Result};
use crate::local::mirror::Mirror;
use crate::local::registry::Registry;
use crate::ranges::RangeSet;
use crate::zone;

const SEARCH_DIR: &str = "search";
const COPY_EXTENSION: &str = "pmtiles";

pub struct KeepZone {
    pub boundary: MultiPolygon<f64>,
    pub max_zoom: u8,
    pub search: Vec<String>,
}

struct Removal {
    copies: Vec<(PathBuf, RangeSet)>,
    search: Vec<PathBuf>,
    bytes: u64,
}

pub fn preview(version_dir: &Path, keep: &[KeepZone]) -> Result<u64> {
    Ok(plan_removal(version_dir, keep)?.bytes)
}

pub fn compact(version_dir: &Path, keep: &[KeepZone]) -> Result<u64> {
    let removal = plan_removal(version_dir, keep)?;
    for (path, needed) in &removal.copies {
        if let Some(mut mirror) = Mirror::open_for_update(path)? {
            mirror.keep_only(needed)?;
        }
    }
    for path in &removal.search {
        fs::remove_file(path)?;
    }
    Ok(removal.bytes)
}

fn plan_removal(version_dir: &Path, keep: &[KeepZone]) -> Result<Removal> {
    let mut copies = Vec::new();
    let mut bytes = 0;
    for entry in fs::read_dir(version_dir)? {
        let path = entry?.path();
        if path.extension().and_then(|it| it.to_str()) != Some(COPY_EXTENSION) {
            continue;
        }
        let Some(mirror) = Mirror::open_existing(&path)? else {
            continue;
        };
        let needed = needed(&mirror, keep)?;
        bytes += mirror
            .present()
            .difference(&needed)
            .iter()
            .map(|range| range.len())
            .sum::<u64>();
        copies.push((path, needed));
    }

    let kept: BTreeSet<&str> = keep
        .iter()
        .flat_map(|zone| zone.search.iter().map(String::as_str))
        .collect();
    let mut search = Vec::new();
    let search_dir = version_dir.join(SEARCH_DIR);
    if search_dir.exists() {
        for entry in fs::read_dir(&search_dir)? {
            let path = entry?.path();
            let name = path
                .file_name()
                .and_then(|it| it.to_str())
                .unwrap_or_default();
            if !kept.contains(name) {
                bytes += fs::metadata(&path)?.len();
                search.push(path);
            }
        }
    }
    Ok(Removal {
        copies,
        search,
        bytes,
    })
}

fn needed(mirror: &Mirror, keep: &[KeepZone]) -> Result<RangeSet> {
    let mut needed = RangeSet::default();
    for zone in keep {
        for range in plan::plan(mirror, &zone.boundary, MIN_ZOOM, zone.max_zoom)?.pieces {
            needed.insert(range);
        }
    }
    Ok(needed)
}

pub fn delete_zone(offline_root: &Path, zone_id: &str) -> Result<u64> {
    let mut registry = Registry::load(offline_root)?;
    let versions = versions_of(&registry, zone_id);
    if versions.is_empty() {
        return Ok(0);
    }
    registry.remove_zone(zone_id);
    registry.save(offline_root)?;

    let mut freed = 0;
    for version in versions {
        freed += prune_version(offline_root, &registry, &version, zone_id)?;
    }
    Ok(freed)
}

pub fn prune(offline_root: &Path, version: &str) -> Result<u64> {
    let registry = Registry::load(offline_root)?;
    prune_version(offline_root, &registry, version, "")
}

fn prune_version(
    offline_root: &Path,
    registry: &Registry,
    version: &str,
    exclude: &str,
) -> Result<u64> {
    let dir = offline_root.join(version);
    if !dir.exists() {
        return Ok(0);
    }
    let keep = keep_zones(registry, version, exclude)?;
    if keep.is_empty() {
        let freed = disk_usage(&dir)?;
        fs::remove_dir_all(&dir)?;
        Ok(freed)
    } else {
        compact(&dir, &keep)
    }
}

pub fn deletion_size(offline_root: &Path, zone_id: &str) -> Result<u64> {
    let registry = Registry::load(offline_root)?;
    let mut total = 0;
    for version in versions_of(&registry, zone_id) {
        let dir = offline_root.join(&version);
        let keep = keep_zones(&registry, &version, zone_id)?;
        total += if keep.is_empty() {
            disk_usage(&dir)?
        } else {
            preview(&dir, &keep)?
        };
    }
    Ok(total)
}

fn versions_of(registry: &Registry, zone_id: &str) -> BTreeSet<String> {
    registry
        .zones()
        .iter()
        .filter(|zone| zone.id == zone_id)
        .map(|zone| zone.version.clone())
        .collect()
}

fn keep_zones(registry: &Registry, version: &str, except: &str) -> Result<Vec<KeepZone>> {
    registry
        .zones()
        .iter()
        .filter(|zone| zone.version == version && zone.id != except)
        .map(|zone| {
            let geojson = zone.boundary.as_deref().ok_or_else(|| {
                Error::Format(format!("{}: confine non salvato nel registro", zone.id))
            })?;
            let value: serde_json::Value =
                serde_json::from_str(geojson).map_err(|error| Error::Format(error.to_string()))?;
            Ok(KeepZone {
                boundary: zone::from_geojson(&value)?,
                max_zoom: zone.max_zoom.unwrap_or(MAX_ZOOM),
                search: zone.search_files(),
            })
        })
        .collect()
}

fn disk_usage(dir: &Path) -> Result<u64> {
    let mut total = 0;
    for entry in fs::read_dir(dir)? {
        let entry = entry?;
        let metadata = entry.metadata()?;
        total += if metadata.is_dir() {
            disk_usage(&entry.path())?
        } else {
            metadata.blocks() * 512
        };
    }
    Ok(total)
}

#[cfg(test)]
mod tests {
    use geo::polygon;

    use super::*;
    use crate::download::source::RangeSource;
    use crate::local::registry::ZoneEntry;
    use crate::pmtiles::testing;
    use crate::ranges::ByteRange;
    use crate::zone::coverage;

    fn square(west: f64, south: f64, east: f64, north: f64) -> MultiPolygon<f64> {
        MultiPolygon(vec![polygon![
            (x: west, y: south), (x: east, y: south), (x: east, y: north), (x: west, y: north),
        ]])
    }

    fn geojson(west: f64, south: f64, east: f64, north: f64) -> String {
        format!(
            r#"{{"type":"Polygon","coordinates":[[[{west},{south}],[{east},{south}],[{east},{north}],[{west},{north}],[{west},{south}]]]}}"#
        )
    }

    struct Online(Vec<u8>);

    impl RangeSource for Online {
        fn read(&self, range: ByteRange) -> Result<Vec<u8>> {
            Ok(self.0[range.start as usize..range.end as usize].to_vec())
        }
    }

    const A: (f64, f64, f64, f64) = (7.30, 45.72, 7.34, 45.76);
    const B: (f64, f64, f64, f64) = (7.70, 45.72, 7.74, 45.76);

    fn version_with_two_zones(name: &str) -> (PathBuf, Online) {
        let root =
            std::env::temp_dir().join(format!("stonemark-compact-{name}-{}", std::process::id()));
        let _ = fs::remove_dir_all(&root);
        let mut tiles = coverage::tiles(&square(A.0, A.1, A.2, A.3), 8, 10);
        tiles.extend(coverage::tiles(&square(B.0, B.1, B.2, B.3), 8, 10));
        tiles.sort_by_key(|tile| tile.id());
        tiles.dedup();
        let content: Vec<_> = tiles
            .iter()
            .map(|tile| (*tile, vec![(tile.id() % 251) as u8; 1000]))
            .collect();
        let online = Online(testing::write(&root.join("online.pmtiles"), &content));

        let copy = root.join("v").join("osm.pmtiles");
        let mut mirror = Mirror::open(&copy, online.0.len() as u64).unwrap();
        for zone in [A, B] {
            for range in plan::plan(&online, &square(zone.0, zone.1, zone.2, zone.3), 0, 10)
                .unwrap()
                .ranges
            {
                mirror.write(range, &online.read(range).unwrap()).unwrap();
            }
        }
        (root, online)
    }

    fn keep(zone: (f64, f64, f64, f64)) -> KeepZone {
        KeepZone {
            boundary: square(zone.0, zone.1, zone.2, zone.3),
            max_zoom: 10,
            search: Vec::new(),
        }
    }

    #[test]
    fn the_zone_left_is_identical_byte_for_byte_and_the_other_is_gone() {
        let (root, online) = version_with_two_zones("identical");
        let version = root.join("v");

        let removed = compact(&version, &[keep(B)]).unwrap();

        assert!(removed > 0);
        let mirror = Mirror::open_existing(&version.join("osm.pmtiles"))
            .unwrap()
            .unwrap();
        let b_pieces = plan::plan(&online, &square(B.0, B.1, B.2, B.3), 0, 10)
            .unwrap()
            .pieces;
        for range in &b_pieces {
            assert_eq!(
                mirror.read(*range).unwrap(),
                Some(online.read(*range).unwrap())
            );
        }
        let only_a = set_of(
            &plan::plan(&online, &square(A.0, A.1, A.2, A.3), 0, 10)
                .unwrap()
                .pieces,
        )
        .difference(&set_of(&b_pieces));
        assert!(!only_a.is_empty());
        assert!(
            only_a
                .iter()
                .all(|range| !mirror.present().contains(*range))
        );
    }

    fn set_of(ranges: &[ByteRange]) -> RangeSet {
        let mut set = RangeSet::default();
        for range in ranges {
            set.insert(*range);
        }
        set
    }

    #[test]
    fn the_preview_counts_what_compaction_removes() {
        let (root, _) = version_with_two_zones("preview");
        let version = root.join("v");
        let previewed = preview(&version, &[keep(B)]).unwrap();
        assert_eq!(compact(&version, &[keep(B)]).unwrap(), previewed);
        assert_eq!(compact(&version, &[keep(B)]).unwrap(), 0);
    }

    #[test]
    fn deleting_zones_compacts_the_version_and_then_removes_it() {
        let (root, _) = version_with_two_zones("delete");
        let offline = root.clone();
        let mut registry = Registry::default();
        for (id, zone) in [("a", A), ("b", B)] {
            registry.record(ZoneEntry {
                id: id.into(),
                version: "v".into(),
                boundary: Some(geojson(zone.0, zone.1, zone.2, zone.3)),
                max_zoom: Some(10),
                ..Default::default()
            });
        }
        registry.save(&offline).unwrap();

        assert!(deletion_size(&offline, "a").unwrap() > 0);
        assert!(delete_zone(&offline, "a").unwrap() > 0);
        assert!(offline.join("v").exists());
        assert_eq!(Registry::load(&offline).unwrap().zones().len(), 1);

        delete_zone(&offline, "b").unwrap();
        assert!(!offline.join("v").exists());
    }

    #[test]
    fn pruning_a_version_without_registered_zones_removes_it() {
        let root = std::env::temp_dir().join(format!("stonemark-prune-{}", std::process::id()));
        let dir = root.join("2026-12-10-abc");
        fs::create_dir_all(dir.join(SEARCH_DIR)).unwrap();
        fs::write(dir.join("osm.pmtiles"), vec![1u8; 10_000]).unwrap();
        fs::write(
            dir.join(SEARCH_DIR).join("valle-d-aosta.sqlite"),
            vec![1u8; 1_000],
        )
        .unwrap();

        let freed = prune(&root, "2026-12-10-abc").unwrap();

        assert!(!dir.exists());
        assert!(freed > 0);
        assert_eq!(prune(&root, "2026-12-10-abc").unwrap(), 0);
        fs::remove_dir_all(&root).unwrap();
    }
}
