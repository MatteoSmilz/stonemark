const A: f64 = 6_378_137.0;
const F: f64 = 1.0 / 298.257_223_563;
const K0: f64 = 0.9996;
const FALSE_EASTING: f64 = 500_000.0;
const FALSE_NORTHING_SOUTH: f64 = 10_000_000.0;
const BANDS: &[u8] = b"CDEFGHJKLMNPQRSTUVWXX";

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Utm {
    pub zone: u8,
    pub band: char,
    pub easting: f64,
    pub northing: f64,
}

pub fn decimal(lon: f64, lat: f64) -> String {
    format!("{lat:.5}, {lon:.5}")
}

pub fn degrees_minutes_seconds(lon: f64, lat: f64) -> String {
    format!("{} {}", dms(lat, 'N', 'S'), dms(lon, 'E', 'O'))
}

pub fn utm_text(lon: f64, lat: f64) -> String {
    let utm = utm(lon, lat);
    format!(
        "{}{} {:.0} {:.0}",
        utm.zone, utm.band, utm.easting, utm.northing
    )
}

pub fn utm(lon: f64, lat: f64) -> Utm {
    let zone = zone(lon, lat);
    let central = f64::from(zone - 1) * 6.0 - 180.0 + 3.0;
    let phi = lat.to_radians();
    let e2 = F * (2.0 - F);
    let ep2 = e2 / (1.0 - e2);
    let (sin, cos, tan) = (phi.sin(), phi.cos(), phi.tan());

    let n = A / (1.0 - e2 * sin * sin).sqrt();
    let t = tan * tan;
    let c = ep2 * cos * cos;
    let a = cos * (lon - central).to_radians();
    let (e4, e6) = (e2 * e2, e2 * e2 * e2);
    let m = A
        * ((1.0 - e2 / 4.0 - 3.0 * e4 / 64.0 - 5.0 * e6 / 256.0) * phi
            - (3.0 * e2 / 8.0 + 3.0 * e4 / 32.0 + 45.0 * e6 / 1024.0) * (2.0 * phi).sin()
            + (15.0 * e4 / 256.0 + 45.0 * e6 / 1024.0) * (4.0 * phi).sin()
            - (35.0 * e6 / 3072.0) * (6.0 * phi).sin());

    let easting = K0
        * n
        * (a + (1.0 - t + c) * a.powi(3) / 6.0
            + (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * ep2) * a.powi(5) / 120.0)
        + FALSE_EASTING;
    let mut northing = K0
        * (m + n
            * tan
            * (a * a / 2.0
                + (5.0 - t + 9.0 * c + 4.0 * c * c) * a.powi(4) / 24.0
                + (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * ep2) * a.powi(6) / 720.0));
    if lat < 0.0 {
        northing += FALSE_NORTHING_SOUTH;
    }
    let band_index =
        (((lat + 80.0) / 8.0).floor() as isize).clamp(0, BANDS.len() as isize - 1) as usize;
    Utm {
        zone,
        band: char::from(BANDS[band_index]),
        easting,
        northing,
    }
}

fn zone(lon: f64, lat: f64) -> u8 {
    if (56.0..64.0).contains(&lat) && (3.0..12.0).contains(&lon) {
        return 32;
    }
    (((lon + 180.0) / 6.0).floor() as i64).rem_euclid(60) as u8 + 1
}

fn dms(value: f64, positive: char, negative: char) -> String {
    let tenths = (value.abs() * 36_000.0).round() as u64;
    let degrees = tenths / 36_000;
    let minutes = tenths % 36_000 / 600;
    let seconds = tenths % 600;
    let hemisphere = if value < 0.0 { negative } else { positive };
    format!(
        "{degrees}°{minutes:02}′{:02},{}″ {hemisphere}",
        seconds / 10,
        seconds % 10
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_origin_is_166_km_from_the_central_meridian_of_zone_31() {
        let utm = utm(0.0, 0.0);
        assert_eq!((utm.zone, utm.band), (31, 'N'));
        assert!((utm.easting - 166_021.44).abs() < 0.1, "{}", utm.easting);
        assert!(utm.northing.abs() < 0.01);
    }

    #[test]
    fn on_a_central_meridian_the_easting_is_500_km() {
        let utm = utm(9.0, 45.0);
        assert_eq!((utm.zone, utm.band), (32, 'T'));
        assert!((utm.easting - 500_000.0).abs() < 0.01);
        assert!((utm.northing - 4_982_950.4).abs() < 1.0, "{}", utm.northing);
    }

    #[test]
    fn italy_spans_three_zones() {
        assert_eq!(utm(7.3, 45.7).zone, 32);
        assert_eq!(utm(12.5, 41.9).zone, 33);
        assert_eq!(utm(18.4, 40.1).zone, 34);
    }

    #[test]
    fn seconds_round_up_into_the_next_minute() {
        assert_eq!(
            dms(45.0 + 59.0 / 60.0 + 59.97 / 3600.0, 'N', 'S'),
            "46°00′00,0″ N"
        );
        assert_eq!(dms(-6.5, 'E', 'O'), "6°30′00,0″ O");
    }

    #[test]
    fn the_three_formats() {
        assert_eq!(decimal(6.8652, 45.8321), "45.83210, 6.86520");
        assert_eq!(
            degrees_minutes_seconds(7.0, 45.5),
            "45°30′00,0″ N 7°00′00,0″ E"
        );
        assert!(utm_text(9.0, 45.0).starts_with("32T 500000 49829"));
    }
}
