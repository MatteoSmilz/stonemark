#[derive(uniffi::Record)]
pub struct ActivityInfo {
    pub id: i64,
    pub started_ms: i64,
    pub ended_ms: Option<i64>,
    pub name: Option<String>,
}

#[derive(uniffi::Record)]
pub struct ActivityEntry {
    pub info: ActivityInfo,
    pub distance_m: f64,
    pub total_ms: i64,
    pub moving_ms: i64,
    pub gain_m: f64,
    pub loss_m: f64,
    pub min_ele_m: Option<f64>,
    pub max_ele_m: Option<f64>,
}

#[derive(uniffi::Record)]
pub struct InterruptedActivity {
    pub info: ActivityInfo,
    pub last_point_ms: Option<i64>,
}

#[derive(uniffi::Record)]
pub struct RecordedPoint {
    pub time_ms: i64,
    pub lat: f64,
    pub lon: f64,
    pub accuracy_m: Option<f64>,
    pub gps_ele_m: Option<f64>,
    pub speed_mps: Option<f64>,
}

#[derive(uniffi::Record)]
pub struct PressureSample {
    pub time_ms: i64,
    pub hpa: f64,
}

#[derive(uniffi::Record)]
pub struct PauseInterval {
    pub start_ms: i64,
    pub end_ms: Option<i64>,
}

#[derive(uniffi::Record)]
pub struct RecordingAlerts {
    pub driving_since_ms: Option<i64>,
    pub walking_in_pause_since_ms: Option<i64>,
    pub driving_in_pause_since_ms: Option<i64>,
}

#[derive(uniffi::Enum)]
pub enum ElevationSource {
    Barometer,
    Terrain,
    Gps,
}

#[derive(uniffi::Record)]
pub struct ActivityStats {
    pub distance_m: f64,
    pub total_ms: i64,
    pub moving_ms: i64,
    pub gain_m: f64,
    pub loss_m: f64,
    pub max_ele_m: Option<f64>,
    pub min_ele_m: Option<f64>,
    pub current_ele_m: Option<f64>,
    pub current_source: Option<ElevationSource>,
    pub stopped_since_ms: Option<i64>,
}

#[derive(uniffi::Record)]
pub struct HighestPoint {
    pub ele_m: f64,
    pub time_ms: i64,
}

#[derive(uniffi::Record)]
pub struct Split {
    pub distance_m: f64,
    pub moving_ms: i64,
    pub ele_change_m: Option<f64>,
}

#[derive(uniffi::Record)]
pub struct ActivityInsights {
    pub ascent_rate: Option<f64>,
    pub descent_rate: Option<f64>,
    pub stops: u32,
    pub stopped_ms: i64,
    pub paused_ms: i64,
    pub highest: Option<HighestPoint>,
    pub splits: Vec<Split>,
    pub standard_ms: Option<i64>,
    pub steepest_ascent: Option<f64>,
    pub steepest_descent: Option<f64>,
}

#[derive(uniffi::Record)]
pub struct TrackSegment {
    pub lat: Vec<f64>,
    pub lon: Vec<f64>,
    pub time_ms: Vec<i64>,
}

#[derive(uniffi::Record)]
pub struct ProfilePoint {
    pub distance_m: f64,
    pub ele_m: f64,
    pub time_ms: i64,
}

#[derive(uniffi::Record)]
pub struct ActivitySummary {
    pub stats: ActivityStats,
    pub track: Vec<TrackSegment>,
    pub profile: Vec<ProfilePoint>,
    pub insights: ActivityInsights,
}
