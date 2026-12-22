use std::collections::HashMap;
use std::fs;
use std::io::Read;
use std::path::Path;

use flate2::read::GzDecoder;
use serde::Deserialize;

use crate::error::{Error, Result};
use crate::index::feature::Feature;

pub(super) const MAGIC: &[u8] = b"SMSI";
pub(super) const FORMAT_VERSION: u32 = 1;
pub(super) const HEADER_LENGTH: u64 = 16;

#[derive(Deserialize)]
pub(super) struct Directory {
    pub(super) classes: HashMap<String, String>,
    pub(super) importance: HashMap<String, (i64, i64)>,
    pub(super) shards: HashMap<String, (u64, u64)>,
}

type Row = (
    String,
    String,
    String,
    String,
    Vec<String>,
    f64,
    f64,
    Option<i64>,
    Option<i64>,
    i64,
    i64,
);

pub(super) fn parse_header(bytes: &[u8]) -> Result<u64> {
    if bytes.len() < HEADER_LENGTH as usize || &bytes[0..4] != MAGIC {
        return Err(Error::Format(
            "indice nazionale: intestazione mancante".into(),
        ));
    }
    let version = u32::from_le_bytes(bytes[4..8].try_into().expect("4 byte"));
    if version != FORMAT_VERSION {
        return Err(Error::Format(format!(
            "indice nazionale: versione {version} non supportata"
        )));
    }
    Ok(u64::from_le_bytes(bytes[8..16].try_into().expect("8 byte")))
}

pub(super) fn directory(compressed: &[u8]) -> Result<Directory> {
    serde_json::from_slice(&gunzip(compressed)?).map_err(invalid)
}

pub(super) fn decode(compressed: &[u8]) -> Result<Vec<Feature>> {
    let rows: Vec<Row> = serde_json::from_slice(&gunzip(compressed)?).map_err(invalid)?;
    Ok(rows
        .into_iter()
        .map(
            |(
                osm,
                layer,
                class,
                name,
                other_names,
                lon,
                lat,
                ele,
                population,
                weight,
                importance,
            )| Feature {
                osm,
                layer,
                class,
                name,
                other_names,
                lon,
                lat,
                ele,
                population,
                weight,
                importance,
            },
        )
        .collect())
}

pub(super) fn exact(bytes: Vec<u8>, length: u64) -> Result<Vec<u8>> {
    if bytes.len() as u64 != length {
        return Err(Error::Format(format!(
            "indice nazionale: {} byte invece di {length}",
            bytes.len()
        )));
    }
    Ok(bytes)
}

pub(super) fn hex(prefix: &str) -> String {
    prefix.bytes().map(|byte| format!("{byte:02x}")).collect()
}

pub(super) fn save(path: &Path, bytes: &[u8]) {
    if let Some(parent) = path.parent() {
        let _ = fs::create_dir_all(parent);
    }
    let temporary = path.with_extension("tmp");
    if fs::write(&temporary, bytes).is_ok() {
        let _ = fs::rename(&temporary, path);
    }
}

fn gunzip(bytes: &[u8]) -> Result<Vec<u8>> {
    let mut out = Vec::new();
    GzDecoder::new(bytes)
        .read_to_end(&mut out)
        .map_err(|error| Error::Format(format!("indice nazionale illeggibile: {error}")))?;
    Ok(out)
}

fn invalid(error: serde_json::Error) -> Error {
    Error::Format(format!("indice nazionale: {error}"))
}
