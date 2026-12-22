mod convert;
mod records;
mod store;

use stonemark_tracking as tracking;

#[derive(Debug, thiserror::Error, uniffi::Error)]
#[uniffi(flat_error)]
pub enum TrackingError {
    #[error("attività non trovata")]
    NotFound,
    #[error("attività già finita")]
    Finished,
    #[error("c'è già un'attività in corso")]
    AlreadyRecording,
    #[error("{0}")]
    Storage(String),
}

impl From<tracking::Error> for TrackingError {
    fn from(error: tracking::Error) -> Self {
        match error {
            tracking::Error::NotFound(_) => TrackingError::NotFound,
            tracking::Error::Finished(_) => TrackingError::Finished,
            tracking::Error::AlreadyRecording(_) => TrackingError::AlreadyRecording,
            other => TrackingError::Storage(other.to_string()),
        }
    }
}
