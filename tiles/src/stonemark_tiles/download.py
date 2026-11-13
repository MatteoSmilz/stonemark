"""Download dei file necessari alla pipeline, saltando quelli già presenti."""

import shutil
import urllib.request
from pathlib import Path

from stonemark_tiles import config


def download(url: str, dest: Path) -> None:
    """Scarica url in dest, se dest non esiste già.

    Scrive su un file temporaneo e lo rinomina solo a download completato,
    così un download interrotto non lascia un file a metà che sembra valido.
    """
    if dest.exists():
        print(f"Già presente: {dest.name}")
        return
    dest.parent.mkdir(parents=True, exist_ok=True)
    partial = dest.with_suffix(dest.suffix + ".part")
    print(f"Scarico {url}")
    with urllib.request.urlopen(url) as response, partial.open("wb") as out:
        shutil.copyfileobj(response, out)
    partial.rename(dest)


def fetch_planetiler() -> Path:
    """Scarica la versione di Planetiler indicata in config."""
    download(config.PLANETILER_URL, config.PLANETILER_JAR)
    return config.PLANETILER_JAR


def fetch_osm() -> Path:
    """Scarica l'estratto OpenStreetMap della regione indicata in config.

    Per aggiornare i dati, cancella il file in data/ e rilancia.
    """
    download(config.OSM_URL, config.OSM_FILE)
    return config.OSM_FILE
