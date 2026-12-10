use stonemark_geo::coordinates;

#[derive(uniffi::Record)]
pub struct Coordinates {
    pub decimal: String,
    pub degrees_minutes_seconds: String,
    pub utm: String,
}

#[uniffi::export]
pub fn format_coordinates(lon: f64, lat: f64) -> Coordinates {
    Coordinates {
        decimal: coordinates::decimal(lon, lat),
        degrees_minutes_seconds: coordinates::degrees_minutes_seconds(lon, lat),
        utm: coordinates::utm_text(lon, lat),
    }
}
