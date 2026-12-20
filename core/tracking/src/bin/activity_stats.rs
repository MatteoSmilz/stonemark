use stonemark_tracking::{Stats, Store, analyze};

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let (path, id) = match args.as_slice() {
        [_, path] => (path, None),
        [_, path, id] => (path, Some(id.parse::<i64>().expect("id non valido"))),
        _ => {
            eprintln!("uso: activity-stats <activities.sqlite> [id]");
            std::process::exit(2);
        }
    };
    let store = Store::open(path).expect("database illeggibile");
    // Senza id: quella in corso, o l'ultima finita
    let activity = match id {
        Some(id) => store.activity(id).unwrap(),
        None => store
            .current()
            .unwrap()
            .or_else(|| store.activities().unwrap().into_iter().next()),
    }
    .expect("nessuna attività");

    let points = store.points(activity.id).unwrap();
    let pauses = store.pauses(activity.id).unwrap();
    let pressure = store.pressure(activity.id).unwrap();
    let with_terrain = points.iter().filter(|p| p.terrain_ele_m.is_some()).count();
    println!(
        "Attività {}: {} punti ({} con il terreno), {} pressioni, {} pause",
        activity.id,
        points.len(),
        with_terrain,
        pressure.len(),
        pauses.len()
    );
    print(
        "con il barometro",
        &analyze(&activity, &points, &pauses, &pressure).stats,
    );
    print(
        "senza barometro",
        &analyze(&activity, &points, &pauses, &[]).stats,
    );
    let insights = analyze(&activity, &points, &pauses, &pressure).insights;
    println!(
        "salita {:?} m/h, discesa {:?} m/h, soste {} ({} s), parziali {}",
        insights.ascent_rate.map(f64::round),
        insights.descent_rate.map(f64::round),
        insights.stops,
        insights.stopped_ms / 1000,
        insights.splits.len(),
    );
}

fn print(label: &str, stats: &Stats) {
    println!(
        "{label:<17} {:>6.2} km  salita {:>5.0} m  discesa {:>5.0} m  quote {:>5.0}-{:<5.0} m",
        stats.distance_m / 1000.0,
        stats.gain_m,
        stats.loss_m,
        stats.min_ele_m.unwrap_or(f64::NAN),
        stats.max_ele_m.unwrap_or(f64::NAN),
    );
}
