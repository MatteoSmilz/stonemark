use geo::MultiPolygon;
use std::path::Path;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex, PoisonError};

use stonemark_offline::download::{
    estimate::{self, CachedSource, Estimate, ReadCache},
    source::HttpSource,
    zone_download::{self, RemoteFile},
};
use stonemark_offline::local::{
    cleanup, compact,
    mirror::Mirror,
    registry::{self, Registry, ZoneEntry},
    store::Store,
    version,
};
use stonemark_offline::ranges::ByteRange;
use stonemark_offline::{Error, zone};

#[derive(uniffi::Record)]
pub struct ZoneFile {
    pub layer: String,
    pub url: String,
    pub size: u64,
}

#[derive(Clone, Copy, Debug, uniffi::Enum)]
pub enum ZoneKind {
    Region,
    Group,
    Area,
    Overview,
}

impl From<ZoneKind> for registry::ZoneKind {
    fn from(kind: ZoneKind) -> Self {
        match kind {
            ZoneKind::Region => Self::Region,
            ZoneKind::Group => Self::Group,
            ZoneKind::Area => Self::Area,
            ZoneKind::Overview => Self::Overview,
        }
    }
}

impl From<registry::ZoneKind> for ZoneKind {
    fn from(kind: registry::ZoneKind) -> Self {
        match kind {
            registry::ZoneKind::Region => Self::Region,
            registry::ZoneKind::Group => Self::Group,
            registry::ZoneKind::Area => Self::Area,
            registry::ZoneKind::Overview => Self::Overview,
        }
    }
}

/// Cosa scaricare e dove.
#[derive(uniffi::Record)]
pub struct ZoneRequest {
    pub zone_id: String,
    pub zone_name: String,
    pub kind: ZoneKind,
    pub version: String,
    pub download_size: u64,
    pub files: Vec<ZoneFile>,
    pub search: Vec<ZoneFile>,
    pub boundary_geojson: String,
    pub max_zoom: Option<u8>,
    pub offline_root: String,
}

#[uniffi::export(with_foreign)]
pub trait ZoneDownloadListener: Send + Sync {
    fn on_progress(&self, layer: String, done: u64, total: u64);
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum OfflineError {
    #[error("rete: {detail}")]
    Network { detail: String },
    #[error("dati non validi: {detail}")]
    Data { detail: String },
    #[error("disco: {detail}")]
    Disk { detail: String },
    #[error("download annullato")]
    Cancelled,
}

impl From<Error> for OfflineError {
    fn from(error: Error) -> Self {
        match error {
            Error::Network(detail) => OfflineError::Network { detail },
            Error::Format(detail) | Error::Zone(detail) => OfflineError::Data { detail },
            Error::Io(error) => OfflineError::Disk {
                detail: error.to_string(),
            },
            Error::Cancelled => OfflineError::Cancelled,
        }
    }
}

#[derive(uniffi::Object, Default)]
pub struct ZoneDownload {
    cancelled: AtomicBool,
}

#[uniffi::export]
impl ZoneDownload {
    #[uniffi::constructor]
    pub fn new() -> Arc<Self> {
        Arc::new(Self::default())
    }

    pub fn cancel(&self) {
        self.cancelled.store(true, Ordering::Relaxed);
    }

    pub fn run(
        &self,
        request: ZoneRequest,
        listener: Arc<dyn ZoneDownloadListener>,
    ) -> Result<(), OfflineError> {
        let area = parse_boundary(&request.boundary_geojson)?;
        let remote = |file: ZoneFile| RemoteFile {
            layer: file.layer,
            url: file.url,
            size: file.size,
        };
        let files: Vec<RemoteFile> = request.files.into_iter().map(remote).collect();
        let search_names: Vec<String> = request
            .search
            .iter()
            .filter_map(|file| file.url.rsplit('/').next())
            .filter(|name| !name.is_empty())
            .map(String::from)
            .collect();
        let search: Vec<RemoteFile> = request.search.into_iter().map(remote).collect();
        zone_download::download_zone(
            &files,
            &search,
            &area,
            request.max_zoom.unwrap_or(zone_download::MAX_ZOOM),
            &Path::new(&request.offline_root).join(&request.version),
            &self.cancelled,
            &mut |layer, progress| {
                listener.on_progress(layer.to_owned(), progress.done, progress.total)
            },
        )?;
        let root = Path::new(&request.offline_root);
        let mut registry = Registry::load(root)?;
        registry.record(ZoneEntry {
            id: request.zone_id,
            name: request.zone_name,
            version: request.version,
            downloaded_at: registry::now(),
            size: request.download_size,
            kind: request.kind.into(),
            boundary: Some(request.boundary_geojson),
            max_zoom: request.max_zoom,
            search: search_names,
        });
        registry.save(root)?;
        Ok(())
    }
}

#[derive(uniffi::Record)]
pub struct LocalBytes {
    pub bytes: Vec<u8>,
    pub file_size: u64,
}

#[derive(uniffi::Object)]
pub struct OfflineStore {
    inner: Mutex<Store>,
}

#[uniffi::export]
impl OfflineStore {
    #[uniffi::constructor]
    pub fn new(directory: String) -> Arc<Self> {
        Arc::new(Self {
            inner: Mutex::new(Store::new(directory)),
        })
    }

    pub fn read(
        &self,
        file_name: String,
        start: u64,
        end: u64,
    ) -> Result<Option<LocalBytes>, OfflineError> {
        let range = ByteRange { start, end };
        let local = self
            .inner
            .lock()
            .unwrap_or_else(PoisonError::into_inner)
            .read(&file_name, range)?;
        Ok(local.map(|local| LocalBytes {
            bytes: local.bytes,
            file_size: local.file_size,
        }))
    }

    pub fn reload(&self) {
        self.inner
            .lock()
            .unwrap_or_else(PoisonError::into_inner)
            .reload();
    }
}

#[derive(uniffi::Record)]
pub struct DownloadedZone {
    pub id: String,
    pub name: String,
    pub version: String,
    pub downloaded_at: u64,
    pub size: u64,
    pub kind: ZoneKind,
    pub boundary_geojson: Option<String>,
    pub max_zoom: Option<u8>,
}

#[uniffi::export]
pub fn downloaded_zones(offline_root: String) -> Result<Vec<DownloadedZone>, OfflineError> {
    let registry = Registry::load(Path::new(&offline_root))?;
    Ok(registry
        .zones()
        .iter()
        .map(|zone| DownloadedZone {
            id: zone.id.clone(),
            name: zone.name.clone(),
            version: zone.version.clone(),
            downloaded_at: zone.downloaded_at,
            size: zone.size,
            kind: zone.kind.into(),
            boundary_geojson: zone.boundary.clone(),
            max_zoom: zone.max_zoom,
        })
        .collect())
}

#[derive(uniffi::Record)]
pub struct MapVersion {
    pub version: String,
    pub needs_update: bool,
    pub available_online: bool,
}

#[uniffi::export]
pub fn choose_map_version(
    offline_root: String,
    latest: String,
    available: Vec<String>,
) -> Result<MapVersion, OfflineError> {
    let registry = Registry::load(Path::new(&offline_root))?;
    let choice = version::choose(&registry, &latest, &available);
    Ok(MapVersion {
        version: choice.version,
        needs_update: choice.needs_update,
        available_online: choice.available_online,
    })
}

#[uniffi::export]
pub fn cleanup_offline(
    offline_root: String,
    in_use: String,
    latest: String,
) -> Result<Vec<String>, OfflineError> {
    Ok(cleanup::cleanup(
        Path::new(&offline_root),
        &in_use,
        &latest,
    )?)
}

#[uniffi::export]
pub fn delete_zone(offline_root: String, zone_id: String) -> Result<u64, OfflineError> {
    Ok(compact::delete_zone(Path::new(&offline_root), &zone_id)?)
}

#[uniffi::export]
pub fn prune_offline(offline_root: String, version: String) -> Result<u64, OfflineError> {
    Ok(compact::prune(Path::new(&offline_root), &version)?)
}

#[uniffi::export]
pub fn deletion_size(offline_root: String, zone_id: String) -> Result<u64, OfflineError> {
    Ok(compact::deletion_size(Path::new(&offline_root), &zone_id)?)
}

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

fn parse_boundary(geojson: &str) -> Result<MultiPolygon<f64>, OfflineError> {
    let value: serde_json::Value =
        serde_json::from_str(geojson).map_err(|error| OfflineError::Data {
            detail: error.to_string(),
        })?;
    Ok(zone::from_geojson(&value)?)
}
