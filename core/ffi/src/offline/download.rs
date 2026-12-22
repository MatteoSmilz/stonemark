use std::path::Path;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};

use stonemark_offline::download::zone_download::{self, RemoteFile};
use stonemark_offline::local::registry::{self, Registry, ZoneEntry};

use super::{OfflineError, ZoneFile, ZoneKind, parse_boundary};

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
