use std::error::Error;
use std::io::Write;
use std::path::Path;
use std::process::ExitCode;
use std::sync::atomic::AtomicBool;
use std::time::Instant;

use stonemark_offline::download::plan;
use stonemark_offline::download::source::{HttpSource, RangeSource};
use stonemark_offline::download::{self, Progress};
use stonemark_offline::local::mirror::Mirror;
use stonemark_offline::zone;
use url::Url;

const LAYERS: [&str; 3] = ["osm", "hillshade", "contours"];
const MB: f64 = 1_048_576.0;

fn main() -> ExitCode {
    match run() {
        Ok(()) => ExitCode::SUCCESS,
        Err(error) => {
            eprintln!("\nErrore: {error}");
            ExitCode::FAILURE
        }
    }
}

fn run() -> Result<(), Box<dyn Error>> {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let [catalog_url, zone_id, output, options @ ..] = args.as_slice() else {
        return Err("uso: zone-download <catalogo> <zona> <cartella> [--verify]".into());
    };
    let verify = options.iter().any(|option| option == "--verify");

    let catalog: serde_json::Value = serde_json::from_slice(&HttpSource::get(catalog_url)?)?;
    let version = catalog["version"]
        .as_str()
        .ok_or("catalogo senza versione")?;
    let entry = catalog["zones"]
        .as_array()
        .and_then(|zones| zones.iter().find(|zone| zone["id"] == zone_id.as_str()))
        .ok_or_else(|| format!("zona {zone_id} non presente nel catalogo"))?;
    let area = zone::from_geojson(&entry["boundary"])?;
    let base = Url::parse(catalog_url)?;
    let never = AtomicBool::new(false);

    for layer in LAYERS {
        let file = &catalog["files"][layer];
        let path = file["url"]
            .as_str()
            .ok_or_else(|| format!("{layer} non nel catalogo"))?;
        let size = file["size"]
            .as_u64()
            .ok_or_else(|| format!("{layer} senza dimensione"))?;
        let name = Path::new(path)
            .file_name()
            .ok_or("indirizzo senza nome di file")?;
        let source = HttpSource::new(base.join(path)?.as_str());

        let started = Instant::now();
        let planned = plan::plan(&source, &area, 0, 14)?;
        let mut mirror = Mirror::open(&Path::new(output).join(version).join(name), size)?;
        download::download(
            &source,
            &mut mirror,
            &planned.ranges,
            &never,
            &mut |progress| {
                show(layer, progress);
            },
        )?;
        println!(" in {:.1} s", started.elapsed().as_secs_f64());

        if verify {
            check(layer, &source, &mirror)?;
        }
    }
    Ok(())
}

fn show(layer: &str, progress: Progress) {
    let percent = progress.done * 100 / progress.total.max(1);
    print!(
        "\r{layer:<10} {percent:>3}%  {:>6.1} / {:.1} MB",
        progress.done as f64 / MB,
        progress.total as f64 / MB
    );
    let _ = std::io::stdout().flush();
}

fn check(layer: &str, source: &impl RangeSource, mirror: &Mirror) -> Result<(), Box<dyn Error>> {
    for &range in mirror.present().iter() {
        let local = mirror.read(range)?.ok_or("pezzo presente ma illeggibile")?;
        if local != source.read(range)? {
            return Err(
                format!("{layer}: i byte di {range:?} non coincidono con l'originale").into(),
            );
        }
    }
    println!(
        "{layer:<10} verificato: {:.1} MB identici all'originale",
        mirror.present().total() as f64 / MB
    );
    Ok(())
}
