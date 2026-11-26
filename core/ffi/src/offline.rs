use std::path::Path;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex, PoisonError};

use stonemark_offline::download::zone_download::{self, RemoteFile};
use stonemark_offline::local::store::Store;
use stonemark_offline::ranges::ByteRange;
use stonemark_offline::{Error, zone};

#[derive(uniffi::Record)]
pub struct ZoneFile {
    pub layer: String,
    pub url: String,
    pub size: u64,
}

/// Cosa scaricare e dove.
#[derive(uniffi::Record)]
pub struct ZoneRequest {
    pub files: Vec<ZoneFile>,
    pub search: Option<ZoneFile>,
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
        let remote = |file: ZoneFile| RemoteFile {
            layer: file.layer,
            url: file.url,
            size: file.size,
        };
        let files: Vec<RemoteFile> = request.files.into_iter().map(remote).collect();
        let search = request.search.map(remote);
        zone_download::download_zone(
            &files,
            search.as_ref(),
            &area,
            Path::new(&request.directory),
            &self.cancelled,
            &mut |layer, progress| {
                listener.on_progress(layer.to_owned(), progress.done, progress.total)
            },
        )?;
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
