use crate::analysis::{Stats, analyze};
use crate::error::Result;
use crate::model::{Activity, Totals};
use crate::storage::{SavedTotals, Store, StoredActivity};

pub const ANALYSIS_VERSION: i64 = 1;

#[derive(Clone, Debug, PartialEq)]
pub struct Entry {
    pub activity: Activity,
    pub totals: Totals,
}

pub fn history(store: &mut Store) -> Result<Vec<Entry>> {
    let mut entries = Vec::new();
    for StoredActivity { activity, saved } in store.history()? {
        let totals = match saved {
            Some(SavedTotals { version, totals }) if version == ANALYSIS_VERSION => totals,
            _ => summarize(store, &activity)?,
        };
        entries.push(Entry { activity, totals });
    }
    Ok(entries)
}

pub fn summarize(store: &mut Store, activity: &Activity) -> Result<Totals> {
    let id = activity.id;
    let analysis = analyze(
        activity,
        &store.points(id)?,
        &store.pauses(id)?,
        &store.pressure(id)?,
    );
    let totals = totals(&analysis.stats);
    store.save_totals(id, &totals, ANALYSIS_VERSION)?;
    Ok(totals)
}

fn totals(stats: &Stats) -> Totals {
    Totals {
        distance_m: stats.distance_m,
        total_ms: stats.total_ms,
        moving_ms: stats.moving_ms,
        gain_m: stats.gain_m,
        loss_m: stats.loss_m,
        min_ele_m: stats.min_ele_m,
        max_ele_m: stats.max_ele_m,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::model::Point;

    fn store(test: &str) -> Store {
        let dir =
            std::env::temp_dir().join(format!("stonemark-history-{test}-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        Store::open(dir.join("activities.sqlite")).unwrap()
    }

    fn walk(store: &mut Store) -> i64 {
        let id = store.start(0).unwrap();
        let points: Vec<Point> = (1..=300)
            .map(|i| Point {
                time_ms: i * 1000,
                lat: 45.5 + i as f64 / 111_195.0,
                lon: 7.3,
                accuracy_m: Some(5.0),
                gps_ele_m: Some(1000.0),
                speed_mps: None,
                terrain_ele_m: None,
            })
            .collect();
        store.add_points(id, &points).unwrap();
        store.finish(id, 300_000).unwrap();
        id
    }

    #[test]
    fn missing_or_old_totals_are_computed_and_saved() {
        let mut store = store("compute");
        let id = walk(&mut store);

        let entries = history(&mut store).unwrap();
        assert_eq!(entries.len(), 1);
        assert!(entries[0].totals.distance_m > 250.0, "{:?}", entries[0]);
        let saved = store.history().unwrap()[0].saved;
        assert_eq!(saved.map(|s| s.version), Some(ANALYSIS_VERSION));

        let stale = Totals {
            distance_m: 0.0,
            ..entries[0].totals
        };
        store.save_totals(id, &stale, ANALYSIS_VERSION - 1).unwrap();
        let entries = history(&mut store).unwrap();
        assert!(entries[0].totals.distance_m > 250.0, "{:?}", entries[0]);
    }

    #[test]
    fn current_totals_are_read_not_recomputed() {
        let mut store = store("read");
        let id = walk(&mut store);
        let mut totals = history(&mut store).unwrap()[0].totals;
        totals.gain_m = 9999.0;
        store.save_totals(id, &totals, ANALYSIS_VERSION).unwrap();
        assert_eq!(history(&mut store).unwrap()[0].totals.gain_m, 9999.0);
    }
}
