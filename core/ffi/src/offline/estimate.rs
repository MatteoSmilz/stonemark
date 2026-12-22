use std::path::Path;
use std::sync::Arc;

use stonemark_offline::download::estimate::{self, CachedSource, Estimate, ReadCache};
use stonemark_offline::download::source::HttpSource;
use stonemark_offline::local::mirror::Mirror;

use super::{OfflineError, ZoneFile, parse_boundary};

#[derive(uniffi::Record)]
pub struct AreaEstimate {
    pub total: u64,
    pub download: u64,
    pub tiles: u64,
    pub area_km2: f64,
}

#[derive(uniffi::Object)]
pub struct AreaEstimator {
    cache: ReadCache,
}

#[uniffi::export]
impl AreaEstimator {
    #[uniffi::constructor]
    pub fn new() -> Arc<Self> {
        Arc::new(Self {
            cache: ReadCache::default(),
        })
    }

    pub fn estimate(
        &self,
        boundary_geojson: String,
        files: Vec<ZoneFile>,
        offline_root: String,
        version: String,
        max_zoom: u8,
    ) -> Result<AreaEstimate, OfflineError> {
        let zone = parse_boundary(&boundary_geojson)?;
        let mut sum = Estimate::default();
        for file in &files {
            let source = CachedSource::new(&file.url, HttpSource::new(&file.url), &self.cache);
            let copy = Path::new(&offline_root)
                .join(&version)
                .join(format!("{}.pmtiles", file.layer));
            let mirror = Mirror::open_existing(&copy)?;
            sum += estimate::estimate(
                &source,
                &zone,
                max_zoom,
                mirror.as_ref().map(Mirror::present),
            )?;
        }
        Ok(AreaEstimate {
            total: sum.total,
            download: sum.download,
            tiles: sum.tiles as u64,
            area_km2: estimate::area_km2(&zone),
        })
    }
}

#[derive(uniffi::Record)]
pub struct ZoneShape {
    pub id: String,
    pub boundary_geojson: String,
}

#[uniffi::export]
pub fn touching_zones(
    boundary_geojson: String,
    candidates: Vec<ZoneShape>,
) -> Result<Vec<String>, OfflineError> {
    let zone = parse_boundary(&boundary_geojson)?;
    let shapes = candidates
        .into_iter()
        .map(|shape| Ok((shape.id, parse_boundary(&shape.boundary_geojson)?)))
        .collect::<Result<Vec<_>, OfflineError>>()?;
    Ok(estimate::touching(&zone, &shapes)
        .into_iter()
        .map(String::from)
        .collect())
}
