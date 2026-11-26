use std::error::Error;
use std::process::ExitCode;
use std::time::Instant;

use stonemark_offline::download::{plan, source::HttpSource};
use stonemark_offline::zone;
use url::Url;

const LAYERS: [&str; 3] = ["osm", "hillshade", "contours"];
const MB: f64 = 1_048_576.0;

fn main() -> ExitCode {
    match run() {
        Ok(()) => ExitCode::SUCCESS,
        Err(error) => {
            eprintln!("Errore: {error}");
            ExitCode::FAILURE
        }
    }
}

fn run() -> Result<(), Box<dyn Error>> {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let [catalog_url, zone_id, zooms @ ..] = args.as_slice() else {
        return Err("uso: zone-plan <catalogo> <zona> [zoom minimo] [zoom massimo]".into());
    };
    let min_zoom: u8 = zooms.first().map_or(Ok(0), |value| value.parse())?;
    let max_zoom: u8 = zooms.get(1).map_or(Ok(14), |value| value.parse())?;

    let catalog: serde_json::Value = serde_json::from_slice(&HttpSource::get(catalog_url)?)?;
    let entry = catalog["zones"]
        .as_array()
        .and_then(|zones| zones.iter().find(|zone| zone["id"] == zone_id.as_str()))
        .ok_or_else(|| format!("zona {zone_id} non presente nel catalogo"))?;
    let area = zone::from_geojson(&entry["boundary"])?;
    let base = Url::parse(catalog_url)?;

    println!("zona {zone_id}, zoom {min_zoom}–{max_zoom}");
    println!(
        "{:<10} {:>9} {:>7} {:>12} {:>13} {:>7}",
        "file", "tasselli", "pezzi", "MB tasselli", "MB scaricati", "secondi"
    );
    let mut total = 0;
    for layer in LAYERS {
        let path = catalog["files"][layer]["url"]
            .as_str()
            .ok_or_else(|| format!("{layer} non nel catalogo"))?;
        let started = Instant::now();
        let file = plan::plan(
            &HttpSource::new(base.join(path)?.as_str()),
            &area,
            min_zoom,
            max_zoom,
        )?;
        total += file.download_bytes();
        println!(
            "{layer:<10} {:>9} {:>7} {:>12.1} {:>13.1} {:>7.1}",
            file.tiles,
            file.ranges.len(),
            file.tile_bytes as f64 / MB,
            file.download_bytes() as f64 / MB,
            started.elapsed().as_secs_f64(),
        );
    }
    let catalog_size = entry["download_size"].as_u64().unwrap_or(0);
    println!(
        "totale da scaricare {:.1} MB (nel catalogo, zoom 0–14: {:.1} MB)",
        total as f64 / MB,
        catalog_size as f64 / MB
    );
    Ok(())
}
