mod download;
mod estimate;
mod local;
mod zones;

use geo::MultiPolygon;

use stonemark_offline::local::registry;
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

fn parse_boundary(geojson: &str) -> Result<MultiPolygon<f64>, OfflineError> {
    let value: serde_json::Value =
        serde_json::from_str(geojson).map_err(|error| OfflineError::Data {
            detail: error.to_string(),
        })?;
    Ok(zone::from_geojson(&value)?)
}
