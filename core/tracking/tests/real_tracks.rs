use std::path::{Path, PathBuf};

use stonemark_geo::haversine_m;
use stonemark_offline::terrain::Terrain;
use stonemark_tracking::{Activity, Point, Stats, analyze};
use time::OffsetDateTime;

fn external_dir() -> PathBuf {
    Path::new(env!("CARGO_MANIFEST_DIR")).join("tests/data/external")
}

fn italy_terrain() -> Option<Terrain> {
    let path =
        Path::new(env!("CARGO_MANIFEST_DIR")).join("../../tiles/build/italia/elevation.pmtiles");
    path.exists().then(|| Terrain::files(&[path]))
}

const WALKING_MPS: f64 = 1.0;

fn read(path: &Path) -> Vec<Point> {
    let xml = without_extensions(std::fs::read_to_string(path).unwrap());
    let gpx = gpx::read(xml.as_bytes()).unwrap();
    let waypoints: Vec<&gpx::Waypoint> = gpx
        .tracks
        .iter()
        .flat_map(|track| &track.segments)
        .flat_map(|segment| &segment.points)
        .collect();
    let untimed = waypoints.iter().all(|waypoint| waypoint.time.is_none());
    let mut walked_ms = 0;
    let mut previous: Option<(f64, f64)> = None;
    waypoints
        .into_iter()
        .filter_map(|waypoint| {
            let (lat, lon) = (waypoint.point().y(), waypoint.point().x());
            let time_ms = if untimed {
                if let Some((previous_lat, previous_lon)) = previous {
                    let meters = haversine_m(previous_lat, previous_lon, lat, lon);
                    walked_ms += ((meters / WALKING_MPS * 1000.0).round() as i64).max(1);
                }
                previous = Some((lat, lon));
                walked_ms
            } else {
                let time = OffsetDateTime::from(waypoint.time?);
                (time.unix_timestamp_nanos() / 1_000_000) as i64
            };
            Some(Point {
                time_ms,
                lat,
                lon,
                accuracy_m: None,
                gps_ele_m: waypoint.elevation,
                speed_mps: waypoint.speed,
                terrain_ele_m: None,
            })
        })
        .collect()
}

fn with_terrain(points: &[Point], terrain: &mut Terrain) -> Vec<Point> {
    points
        .iter()
        .map(|p| Point {
            terrain_ele_m: terrain.elevation(p.lat, p.lon),
            ..*p
        })
        .collect()
}

fn without_extensions(mut xml: String) -> String {
    const OPEN: &str = "<extensions>";
    const CLOSE: &str = "</extensions>";
    xml = xml.replace("<extensions/>", "");
    while let Some(start) = xml.find(OPEN) {
        let Some(length) = xml[start..].find(CLOSE) else {
            break;
        };
        xml.replace_range(start..start + length + CLOSE.len(), "");
    }
    xml
}

fn stats_of(points: &[Point]) -> Stats {
    let activity = Activity {
        id: 1,
        started_ms: points.first().unwrap().time_ms,
        ended_ms: Some(points.last().unwrap().time_ms),
        name: None,
    };
    analyze(&activity, points, &[], &[]).stats
}

fn tracks() -> Vec<PathBuf> {
    let Ok(entries) = std::fs::read_dir(external_dir()) else {
        return Vec::new();
    };
    let mut paths: Vec<PathBuf> = entries
        .filter_map(|entry| entry.ok().map(|e| e.path()))
        .filter(|path| path.extension().is_some_and(|ext| ext == "gpx"))
        .collect();
    paths.sort();
    paths
}

#[test]
fn real_tracks_give_plausible_stats() {
    let paths = tracks();
    if paths.is_empty() {
        println!("Nessuna traccia in {}", external_dir().display());
        return;
    }
    let mut terrain = italy_terrain();
    if terrain.is_none() {
        println!("Senza tiles/build/italia/elevation.pmtiles: solo le quote del GPS");
    }
    println!(
        "{:<28} {:>7} {:>6} {:>6} {:>8} {:>8} {:>8} {:>8} {:>7} {:>7} {:>11}",
        "traccia",
        "terreno",
        "punti",
        "ogni s",
        "km",
        "totale",
        "in mov.",
        "km/h",
        "salita",
        "discesa",
        "quote"
    );
    for path in paths {
        let name = path.file_name().unwrap().to_string_lossy();
        let points = read(&path);
        if points.len() < 2 {
            println!("{name:<28} meno di due punti con orario");
            continue;
        }
        check(&name, &points);
        if let Some(terrain) = terrain.as_mut() {
            let points = with_terrain(&points, terrain);
            if points.iter().any(|p| p.terrain_ele_m.is_some()) {
                check(&name, &points);
            }
        }
    }
}

fn check(name: &str, points: &[Point]) {
    let stats = stats_of(points);
    let covered = points.iter().filter(|p| p.terrain_ele_m.is_some()).count();
    let covered = format!("{:.0}%", 100.0 * covered as f64 / points.len() as f64);
    let interval_s = stats.total_ms as f64 / 1000.0 / (points.len() - 1) as f64;
    let km = stats.distance_m / 1000.0;
    let moving_h = stats.moving_ms as f64 / 3_600_000.0;
    let speed = if moving_h > 0.0 { km / moving_h } else { 0.0 };
    println!(
        "{:<28} {:>7} {:>6} {:>6.1} {:>8.2} {:>8} {:>8} {:>8.1} {:>7.0} {:>7.0} {:>5.0}-{:<5.0}",
        name,
        covered,
        points.len(),
        interval_s,
        km,
        duration(stats.total_ms),
        duration(stats.moving_ms),
        speed,
        stats.gain_m,
        stats.loss_m,
        stats.min_ele_m.unwrap_or(f64::NAN),
        stats.max_ele_m.unwrap_or(f64::NAN),
    );

    assert!(stats.moving_ms <= stats.total_ms, "{name}: {stats:?}");
    assert!(
        stats.distance_m.is_finite() && stats.distance_m >= 0.0,
        "{name}: {stats:?}"
    );
    assert!(
        stats.gain_m >= 0.0 && stats.loss_m >= 0.0,
        "{name}: {stats:?}"
    );
}

fn duration(ms: i64) -> String {
    let minutes = ms / 60_000;
    format!("{}h{:02}", minutes / 60, minutes % 60)
}
