use std::fmt::Write;

use crate::model::Point;

pub fn gpx(name: &str, started_ms: i64, segments: &[Vec<(Point, Option<f64>)>]) -> String {
    let name = escape(name);
    let mut out = String::new();
    let _ = writeln!(out, r#"<?xml version="1.0" encoding="UTF-8"?>"#);
    let _ = writeln!(
        out,
        r#"<gpx version="1.1" creator="Stonemark" xmlns="http://www.topografix.com/GPX/1/1">"#
    );
    let _ = writeln!(
        out,
        "  <metadata><name>{name}</name><time>{}</time></metadata>",
        iso8601(started_ms)
    );
    let _ = writeln!(out, "  <trk>");
    let _ = writeln!(out, "    <name>{name}</name>");
    let _ = writeln!(out, "    <type>hiking</type>");
    for segment in segments.iter().filter(|segment| !segment.is_empty()) {
        let _ = writeln!(out, "    <trkseg>");
        for (point, ele) in segment {
            let _ = write!(
                out,
                r#"      <trkpt lat="{:.7}" lon="{:.7}">"#,
                point.lat, point.lon
            );
            if let Some(ele) = ele {
                let _ = write!(out, "<ele>{ele:.1}</ele>");
            }
            let _ = writeln!(out, "<time>{}</time></trkpt>", iso8601(point.time_ms));
        }
        let _ = writeln!(out, "    </trkseg>");
    }
    let _ = writeln!(out, "  </trk>");
    let _ = writeln!(out, "</gpx>");
    out
}

fn escape(text: &str) -> String {
    text.replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
        .replace('"', "&quot;")
        .replace('\'', "&apos;")
}

fn iso8601(ms: i64) -> String {
    let seconds = ms.div_euclid(1000);
    let (days, rest) = (seconds.div_euclid(86_400), seconds.rem_euclid(86_400));
    let (year, month, day) = civil(days);
    format!(
        "{year:04}-{month:02}-{day:02}T{:02}:{:02}:{:02}Z",
        rest / 3600,
        rest / 60 % 60,
        rest % 60
    )
}

fn civil(days: i64) -> (i64, i64, i64) {
    let z = days + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z.rem_euclid(146_097);
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let day = doy - (153 * mp + 2) / 5 + 1;
    let month = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = yoe + era * 400 + i64::from(month <= 2);
    (year, month, day)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn point(time_ms: i64, lat: f64) -> Point {
        Point {
            time_ms,
            lat,
            lon: 7.3,
            accuracy_m: None,
            gps_ele_m: None,
            speed_mps: None,
            terrain_ele_m: None,
        }
    }

    #[test]
    fn dates_in_utc() {
        assert_eq!(iso8601(0), "1970-01-01T00:00:00Z");
        assert_eq!(iso8601(1_000_000_000_000), "2001-09-09T01:46:40Z");
        assert_eq!(iso8601(951_782_400_000), "2000-02-29T00:00:00Z");
        assert_eq!(iso8601(1_797_688_146_251), "2026-12-19T13:49:06Z");
    }

    #[test]
    fn names_are_escaped() {
        assert_eq!(
            escape(r#"Lago & "rifugio" <2>"#),
            "Lago &amp; &quot;rifugio&quot; &lt;2&gt;"
        );
    }

    #[test]
    fn the_file_reads_back_with_its_segments_and_elevations() {
        let segments = vec![
            vec![
                (point(1000, 45.5), Some(1000.0)),
                (point(2000, 45.5001), Some(1001.5)),
            ],
            vec![(point(600_000, 45.51), None)],
        ];
        let text = gpx("Lago & rifugio", 0, &segments);
        let parsed = ::gpx::read(text.as_bytes()).unwrap();
        let track = &parsed.tracks[0];
        assert_eq!(track.name.as_deref(), Some("Lago & rifugio"));
        assert_eq!(track.segments.len(), 2);
        assert_eq!(track.segments[0].points.len(), 2);
        assert_eq!(track.segments[0].points[1].elevation, Some(1001.5));
        assert_eq!(track.segments[1].points[0].elevation, None);
    }
}
