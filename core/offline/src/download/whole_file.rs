use std::fs;
use std::path::Path;

use super::source::HttpSource;
use super::zone_download::RemoteFile;
use crate::error::{Error, Result};

pub fn download_whole(file: &RemoteFile, path: &Path) -> Result<()> {
    if fs::metadata(path).is_ok_and(|metadata| metadata.len() == file.size) {
        return Ok(());
    }
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent)?;
    }
    let bytes = HttpSource::get(&file.url)?;
    if bytes.len() as u64 != file.size {
        return Err(Error::Network(format!(
            "{}: {} byte invece di {}",
            file.url,
            bytes.len(),
            file.size
        )));
    }
    let temporary = path.with_file_name(format!(
        "{}.tmp",
        path.file_name()
            .and_then(|name| name.to_str())
            .unwrap_or("download")
    ));
    fs::write(&temporary, &bytes)?;
    fs::rename(&temporary, path)?;
    Ok(())
}
