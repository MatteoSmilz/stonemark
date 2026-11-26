use std::error::Error;
use std::process::ExitCode;

use stonemark_search::Searcher;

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
    let mut args: Vec<String> = std::env::args().skip(1).collect();
    let near = match args.iter().position(|arg| arg == "--near") {
        Some(position) => {
            let value = args
                .get(position + 1)
                .ok_or("--near vuole longitudine,latitudine")?
                .clone();
            args.drain(position..=position + 1);
            let (lon, lat) = value
                .split_once(',')
                .ok_or("--near vuole longitudine,latitudine")?;
            Some((lon.parse()?, lat.parse()?))
        }
        None => None,
    };
    let [text, indexes @ ..] = args.as_slice() else {
        return Err("uso: search [--near lon,lat] \"<testo>\" <indice.sqlite>...".into());
    };
    let searcher = Searcher::open(indexes)?;
    println!(
        "{:>5}  {:>5} {:>5} {:>5} {:>5}  {:<40} {:<16} altri",
        "totale", "nome", "class", "impor", "dist", "nome", "classe"
    );
    for result in searcher.search(text, near, 15)? {
        let score = result.score;
        println!(
            "{:>6.3}  {:>5.2} {:>5.2} {:>5.2} {:>5.2}  {:<40} {:<16} {}",
            score.total,
            score.name,
            score.class,
            score.importance,
            score.distance,
            result.feature.name,
            result.feature.class,
            if result.similar > 0 {
                format!("+{}", result.similar)
            } else {
                String::new()
            },
        );
    }
    Ok(())
}
