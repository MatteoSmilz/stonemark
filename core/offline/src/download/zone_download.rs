use std::path::Path;
use std::sync::atomic::{AtomicBool, Ordering};

use geo::MultiPolygon;

use super::plan;
use super::source::HttpSource;
use super::whole_file::download_whole;
use super::{Progress, download};
use crate::error::{Error, Result};
use crate::local::mirror::Mirror;

pub const MIN_ZOOM: u8 = 0;
pub const MAX_ZOOM: u8 = 14;

pub struct RemoteFile {
    pub layer: String,
    pub url: String,
    pub size: u64,
}

pub fn download_zone(
    files: &[RemoteFile],
    search: &[RemoteFile],
    zone: &MultiPolygon<f64>,
    max_zoom: u8,
    directory: &Path,
    cancel: &AtomicBool,
    on_progress: &mut dyn FnMut(&str, Progress),
) -> Result<()> {
    for file in files {
        let source = HttpSource::new(&file.url);
        let planned = plan::plan(&source, zone, MIN_ZOOM, max_zoom)?;
        let mut mirror = Mirror::open(&directory.join(file_name(&file.url)?), file.size)?;
        download(
            &source,
            &mut mirror,
            &planned.ranges,
            cancel,
            &mut |progress| {
                on_progress(&file.layer, progress);
            },
        )?;
    }
    for file in search {
        if cancel.load(Ordering::Relaxed) {
            return Err(Error::Cancelled);
        }
        on_progress(
            &file.layer,
            Progress {
                done: 0,
                total: file.size,
            },
        );
        download_whole(file, &directory.join("search").join(file_name(&file.url)?))?;
        on_progress(
            &file.layer,
            Progress {
                done: file.size,
                total: file.size,
            },
        );
    }
    Ok(())
}

fn file_name(url: &str) -> Result<&str> {
    url.rsplit('/')
        .next()
        .filter(|name| !name.is_empty())
        .ok_or_else(|| Error::Format(format!("indirizzo senza nome di file: {url}")))
}
