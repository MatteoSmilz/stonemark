use std::path::Path;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};

use stonemark_offline::zone_download::{self, RemoteFile};
use stonemark_offline::{Error, zone};

#[derive(uniffi::Record)]
pub struct ZoneFile {
    pub layer: String,
    pub url: String,
    pub size: u64,
}

#[derive(uniffi::Record)]
pub struct ZoneRequest {
    pub files: Vec<ZoneFile>,
    pub boundary_geojson: String,
    pub directory: String,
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
        let boundary: serde_json::Value =
            serde_json::from_str(&request.boundary_geojson).map_err(|error| {
                OfflineError::Data {
                    detail: error.to_string(),
                }
            })?;
        let area = zone::from_geojson(&boundary)?;
        let files: Vec<RemoteFile> = request
            .files
            .into_iter()
            .map(|file| RemoteFile {
                layer: file.layer,
                url: file.url,
                size: file.size,
            })
            .collect();
        zone_download::download_zone(
            &files,
            &area,
            Path::new(&request.directory),
            &self.cancelled,
            &mut |layer, progress| {
                listener.on_progress(layer.to_owned(), progress.done, progress.total);
            },
        )?;
        Ok(())
    }
}
