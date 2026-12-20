#[derive(Clone, Debug, PartialEq)]
pub struct Activity {
    pub id: i64,
    pub started_ms: i64,
    pub ended_ms: Option<i64>,
    pub name: Option<String>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Point {
    pub time_ms: i64,
    pub lat: f64,
    pub lon: f64,
    pub accuracy_m: Option<f64>,
    pub gps_ele_m: Option<f64>,
    pub speed_mps: Option<f64>,
    pub terrain_ele_m: Option<f64>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Pressure {
    pub time_ms: i64,
    pub hpa: f64,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Pause {
    pub start_ms: i64,
    pub end_ms: Option<i64>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Totals {
    pub distance_m: f64,
    pub total_ms: i64,
    pub moving_ms: i64,
    pub gain_m: f64,
    pub loss_m: f64,
    pub min_ele_m: Option<f64>,
    pub max_ele_m: Option<f64>,
}
