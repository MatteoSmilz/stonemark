uniffi::setup_scaffolding!();

mod track;
mod types;

pub use track::summarize_track;
pub use types::{TrackPoint, TrackSummary};
