use std::sync::{Arc, Mutex, PoisonError};

use stonemark_offline::local::store::Store;
use stonemark_offline::ranges::ByteRange;

use super::OfflineError;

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
