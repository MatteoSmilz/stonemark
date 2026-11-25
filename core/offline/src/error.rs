use thiserror::Error;

#[derive(Debug, Error)]
pub enum Error {
    #[error("rete: {0}")]
    Network(String),
    #[error("file PMTiles non valido: {0}")]
    Format(String),
    #[error("zona non valida: {0}")]
    Zone(String),
    #[error("disco: {0}")]
    Io(#[from] std::io::Error),
    #[error("download annullato")]
    Cancelled,
}

pub type Result<T> = std::result::Result<T, Error>;
