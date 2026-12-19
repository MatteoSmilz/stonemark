use std::path::PathBuf;

use stonemark_offline::terrain::Terrain;

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let [_, path, lat, lon] = args.as_slice() else {
        eprintln!("uso: terrain-at <elevation.pmtiles> <latitudine> <longitudine>");
        std::process::exit(2);
    };
    let mut terrain = Terrain::files(&[PathBuf::from(path)]);
    match terrain.elevation(lat.parse().unwrap(), lon.parse().unwrap()) {
        Some(height) => println!("{height:.1} m"),
        None => println!("nessuna quota"),
    }
}
