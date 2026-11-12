#[derive(Debug, Clone, Copy, PartialEq)]
pub struct TrackPoint {
    pub lat: f64,
    pub lon: f64,
    pub ele: Option<f64>,
    pub time_ms: i64,
}

#[cfg(test)]
impl TrackPoint {
    pub(crate) fn test_point(lat: f64, lon: f64, ele: f64) -> Self {
        Self {
            lat,
            lon,
            ele: Some(ele),
            time_ms: 0,
        }
    }
}
