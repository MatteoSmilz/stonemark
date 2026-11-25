use std::path::Path;
use std::sync::atomic::AtomicBool;

use geo::MultiPolygon;

use crate::download::{self, Progress};
use crate::error::{Error, Result};
use crate::mirror::Mirror;
use crate::plan;
use crate::source::HttpSource;

pub const MIN_ZOOM: u8 = 0;
pub const MAX_ZOOM: u8 = 14;

pub struct RemoteFile {
    pub layer: String,
    pub url: String,
    pub size: u64,
}

pub fn download_zone(
    files: &[RemoteFile],
    zone: &MultiPolygon<f64>,
    directory: &Path,
    cancel: &AtomicBool,
    on_progress: &mut dyn FnMut(&str, Progress),
) -> Result<()> {
    for file in files {
        let name = file
            .url
            .rsplit('/')
            .next()
            .filter(|name| !name.is_empty())
            .ok_or_else(|| Error::Format(format!("indirizzo senza nome di file: {}", file.url)))?;
        let source = HttpSource::new(&file.url);
        let planned = plan::plan(&source, zone, MIN_ZOOM, MAX_ZOOM)?;
        let mut mirror = Mirror::open(&directory.join(name), file.size)?;
        download::download(
            &source,
            &mut mirror,
            &planned.ranges,
            cancel,
            &mut |progress| {
                on_progress(&file.layer, progress);
            },
        )?;
    }
    Ok(())
}
