uniffi::setup_scaffolding!();

mod coordinates;
mod offline;
mod search;
mod track;
mod types;

pub use track::summarize_track;
pub use types::{TrackPoint, TrackSummary};
