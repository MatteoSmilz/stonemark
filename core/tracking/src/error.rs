use thiserror::Error;

#[derive(Debug, Error)]
pub enum Error {
    #[error("database: {0}")]
    Database(#[from] rusqlite::Error),
    #[error("attività {0} non trovata")]
    NotFound(i64),
    #[error("attività {0} già finita")]
    Finished(i64),
    #[error("c'è già un'attività in corso ({0})")]
    AlreadyRecording(i64),
    #[error("database con schema {found}, più recente di quello che l'app conosce ({supported})")]
    NewerSchema { found: i64, supported: i64 },
}

pub type Result<T> = std::result::Result<T, Error>;
