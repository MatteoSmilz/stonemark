use std::path::Path;

use stonemark_offline::local::{cleanup, compact, registry::Registry, version};

use super::{OfflineError, ZoneKind};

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
