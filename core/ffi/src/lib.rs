uniffi::setup_scaffolding!();

mod offline;
mod track;
mod types;

pub use track::summarize_track;
pub use types::{TrackPoint, TrackSummary};
