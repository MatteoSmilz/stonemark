use stonemark_geo as geo;

#[derive(Debug, Clone, uniffi::Record)]
pub struct TrackPoint {
    pub lat: f64,
    pub lon: f64,
    pub ele: Option<f64>,
    pub time_ms: i64,
}

impl From<TrackPoint> for geo::TrackPoint {
    fn from(p: TrackPoint) -> Self {
        Self {
            lat: p.lat,
            lon: p.lon,
            ele: p.ele,
            time_ms: p.time_ms,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct TrackSummary {
    pub distance_m: f64,
    pub gain_m: f64,
    pub loss_m: f64,
}
