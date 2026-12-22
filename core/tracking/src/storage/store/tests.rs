use std::path::PathBuf;

use rusqlite::Connection;

use super::{SavedTotals, Store};
use crate::error::Error;
use crate::model::{Pause, Point, Pressure, Totals};
use crate::storage::schema;

fn database(test: &str) -> PathBuf {
    let dir =
        std::env::temp_dir().join(format!("stonemark-tracking-{test}-{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&dir);
    std::fs::create_dir_all(&dir).unwrap();
    dir.join("activities.sqlite")
}

fn point(time_ms: i64) -> Point {
    Point {
        time_ms,
        lat: 45.5 + time_ms as f64 / 1e7,
        lon: 7.3,
        accuracy_m: Some(5.0),
        gps_ele_m: Some(1500.0),
        speed_mps: Some(1.2),
        terrain_ele_m: None,
    }
}

#[test]
fn a_new_database_gets_the_current_schema_and_reopens() {
    let path = database("schema");
    drop(Store::open(&path).unwrap());
    let store = Store::open(&path).unwrap();
    let version: i64 = store
        .conn
        .pragma_query_value(None, "user_version", |row| row.get(0))
        .unwrap();
    assert_eq!(version, schema::VERSION);
}

#[test]
fn a_newer_schema_is_refused() {
    let path = database("newer");
    let store = Store::open(&path).unwrap();
    store.conn.pragma_update(None, "user_version", 99).unwrap();
    drop(store);
    assert!(matches!(
        Store::open(&path),
        Err(Error::NewerSchema { found: 99, .. })
    ));
}

#[test]
fn a_version_1_database_is_migrated_keeping_its_points() {
    let path = database("migrate");
    {
        let conn = Connection::open(&path).unwrap();
        conn.execute_batch(include_str!("../../../migrations/0001_activities.sql"))
            .unwrap();
        conn.pragma_update(None, "user_version", 1).unwrap();
        conn.execute("INSERT INTO activity (started_ms) VALUES (0)", [])
            .unwrap();
        conn.execute(
            "INSERT INTO point (activity, time_ms, lat, lon, gps_ele_m)
             VALUES (1, 1000, 45.5, 7.3, 1500.0)",
            [],
        )
        .unwrap();
    }
    let store = Store::open(&path).unwrap();
    let points = store.points(1).unwrap();
    assert_eq!(points.len(), 1);
    assert_eq!(points[0].gps_ele_m, Some(1500.0));
    assert_eq!(points[0].terrain_ele_m, None);
}

#[test]
fn the_terrain_elevation_is_stored_with_the_point() {
    let mut store = Store::open(database("terrain")).unwrap();
    let id = store.start(0).unwrap();
    let with_terrain = Point {
        terrain_ele_m: Some(1487.5),
        ..point(1000)
    };
    store.add_points(id, &[with_terrain, point(2000)]).unwrap();
    let stored: Vec<Option<f64>> = store
        .points(id)
        .unwrap()
        .iter()
        .map(|p| p.terrain_ele_m)
        .collect();
    assert_eq!(stored, [Some(1487.5), None]);
}

#[test]
fn points_come_back_in_time_order_and_duplicates_are_ignored() {
    let mut store = Store::open(database("points")).unwrap();
    let id = store.start(0).unwrap();
    store.add_points(id, &[point(2000), point(1000)]).unwrap();
    store
        .add_points(id, &[point(1000), point(2000), point(3000)])
        .unwrap();
    let times: Vec<i64> = store
        .points(id)
        .unwrap()
        .iter()
        .map(|p| p.time_ms)
        .collect();
    assert_eq!(times, [1000, 2000, 3000]);
}

#[test]
fn the_activity_in_progress_survives_reopening() {
    let path = database("resume");
    let id = {
        let mut store = Store::open(&path).unwrap();
        let id = store.start(0).unwrap();
        store.add_points(id, &[point(1000)]).unwrap();
        id
    };
    let mut store = Store::open(&path).unwrap();
    assert_eq!(store.current().unwrap().map(|a| a.id), Some(id));
    assert!(matches!(store.start(5000), Err(Error::AlreadyRecording(found)) if found == id));
    store.add_points(id, &[point(2000)]).unwrap();
    assert_eq!(store.points(id).unwrap().len(), 2);
}

#[test]
fn deleting_removes_points_pressure_and_pauses() {
    let mut store = Store::open(database("delete")).unwrap();
    let id = store.start(0).unwrap();
    store.add_points(id, &[point(1000)]).unwrap();
    store
        .add_pressure(
            id,
            &[Pressure {
                time_ms: 1000,
                hpa: 850.0,
            }],
        )
        .unwrap();
    store.pause(id, 2000).unwrap();
    store.finish(id, 3000).unwrap();

    store.delete(id).unwrap();

    assert!(store.activity(id).unwrap().is_none());
    assert!(store.points(id).unwrap().is_empty());
    assert!(store.pressure(id).unwrap().is_empty());
    assert!(store.pauses(id).unwrap().is_empty());
    assert!(matches!(store.delete(id), Err(Error::NotFound(_))));
}

#[test]
fn renaming_an_activity() {
    let mut store = Store::open(database("rename")).unwrap();
    let id = store.start(0).unwrap();
    store.rename(id, Some("Rifugio Bertone")).unwrap();
    assert_eq!(
        store.activity(id).unwrap().unwrap().name.as_deref(),
        Some("Rifugio Bertone")
    );
    assert!(matches!(
        store.rename(id + 1, None),
        Err(Error::NotFound(_))
    ));
}

#[test]
fn missing_terrain_can_be_filled_later() {
    let mut store = Store::open(database("fill")).unwrap();
    let id = store.start(0).unwrap();
    let with_terrain = Point {
        terrain_ele_m: Some(1487.5),
        ..point(1000)
    };
    store
        .add_points(id, &[with_terrain, point(2000), point(3000)])
        .unwrap();
    let missing: Vec<i64> = store
        .points_without_terrain(id)
        .unwrap()
        .iter()
        .map(|p| p.time_ms)
        .collect();
    assert_eq!(missing, [2000, 3000]);

    store.set_terrain(id, &[(2000, 1490.0)]).unwrap();
    let stored: Vec<Option<f64>> = store
        .points(id)
        .unwrap()
        .iter()
        .map(|p| p.terrain_ele_m)
        .collect();
    assert_eq!(stored, [Some(1487.5), Some(1490.0), None]);
}

#[test]
fn totals_are_saved_with_their_version_and_only_finished_activities_are_listed() {
    let mut store = Store::open(database("totals")).unwrap();
    let finished = store.start(0).unwrap();
    store.finish(finished, 60_000).unwrap();
    let totals = Totals {
        distance_m: 1234.0,
        total_ms: 60_000,
        moving_ms: 50_000,
        gain_m: 120.0,
        loss_m: 80.0,
        min_ele_m: Some(1000.0),
        max_ele_m: None,
    };
    store.save_totals(finished, &totals, 7).unwrap();
    store.start(100_000).unwrap();

    let history = store.history().unwrap();
    assert_eq!(history.len(), 1);
    assert_eq!(history[0].activity.id, finished);
    assert_eq!(history[0].saved, Some(SavedTotals { version: 7, totals }));
    assert!(matches!(
        store.save_totals(finished + 9, &totals, 7),
        Err(Error::NotFound(_))
    ));
}

#[test]
fn finishing_moves_everything_into_the_main_file() {
    let path = database("checkpoint");
    let mut store = Store::open(&path).unwrap();
    let id = store.start(0).unwrap();
    store.add_points(id, &[point(1000), point(2000)]).unwrap();
    store.finish(id, 3000).unwrap();
    let wal = path.with_file_name("activities.sqlite-wal");
    let size = std::fs::metadata(&wal).map(|m| m.len()).unwrap_or(0);
    assert_eq!(size, 0, "WAL di {size} byte");
}

#[test]
fn the_last_point_of_an_activity() {
    let mut store = Store::open(database("last")).unwrap();
    let id = store.start(0).unwrap();
    assert_eq!(store.last_point_ms(id).unwrap(), None);
    store.add_points(id, &[point(2000), point(1000)]).unwrap();
    assert_eq!(store.last_point_ms(id).unwrap(), Some(2000));
}

#[test]
fn finishing_while_paused_ends_where_the_pause_began() {
    let mut store = Store::open(database("finish")).unwrap();
    let id = store.start(0).unwrap();
    store.add_points(id, &[point(500)]).unwrap();
    store.pause(id, 1000).unwrap();
    store.pause(id, 1500).unwrap();
    store.resume(id, 2000).unwrap();
    store.add_points(id, &[point(2500)]).unwrap();
    store.pause(id, 3000).unwrap();
    store.add_points(id, &[point(3500)]).unwrap();
    store.finish(id, 4000).unwrap();

    assert_eq!(
        store.pauses(id).unwrap(),
        [Pause {
            start_ms: 1000,
            end_ms: Some(2000)
        }]
    );
    assert_eq!(store.activity(id).unwrap().unwrap().ended_ms, Some(3000));
    let times: Vec<i64> = store
        .points(id)
        .unwrap()
        .iter()
        .map(|p| p.time_ms)
        .collect();
    assert_eq!(times, [500, 2500]);
    assert!(store.current().unwrap().is_none());
    assert!(matches!(
        store.add_points(id, &[point(5000)]),
        Err(Error::Finished(_))
    ));
}

#[test]
fn trimming_keeps_only_the_interval() {
    let mut store = Store::open(database("trim")).unwrap();
    let id = store.start(0).unwrap();
    let points: Vec<Point> = (1..=10).map(|i| point(i * 1000)).collect();
    store.add_points(id, &points).unwrap();
    store.pause(id, 2000).unwrap();
    store.resume(id, 3000).unwrap();
    store.pause(id, 8000).unwrap();
    store.resume(id, 9500).unwrap();
    store.finish(id, 10_000).unwrap();

    store.trim(id, 2500, 9000).unwrap();

    let times: Vec<i64> = store
        .points(id)
        .unwrap()
        .iter()
        .map(|p| p.time_ms)
        .collect();
    assert_eq!(times, [3000, 4000, 5000, 6000, 7000, 8000, 9000]);
    assert_eq!(
        store.pauses(id).unwrap(),
        [
            Pause {
                start_ms: 2500,
                end_ms: Some(3000)
            },
            Pause {
                start_ms: 8000,
                end_ms: Some(9000)
            },
        ]
    );
    let activity = store.activity(id).unwrap().unwrap();
    assert_eq!((activity.started_ms, activity.ended_ms), (2500, Some(9000)));
}

#[test]
fn deleting_points_in_an_interval() {
    let mut store = Store::open(database("delete-points")).unwrap();
    let id = store.start(0).unwrap();
    let points: Vec<Point> = (1..=5).map(|i| point(i * 1000)).collect();
    store.add_points(id, &points).unwrap();
    store.delete_points(id, 2000, 4000).unwrap();
    let times: Vec<i64> = store
        .points(id)
        .unwrap()
        .iter()
        .map(|p| p.time_ms)
        .collect();
    assert_eq!(times, [1000, 4000, 5000]);
}
