use thiserror::Error;

#[derive(Debug, Error)]
pub enum Error {
    #[error("indice di ricerca: {0}")]
    Database(#[from] rusqlite::Error),
    #[error("indice di ricerca non valido: {0}")]
    Format(String),
    #[error("rete: {0}")]
    Network(String),
}

pub type Result<T> = std::result::Result<T, Error>;
