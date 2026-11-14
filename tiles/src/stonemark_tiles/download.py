import shutil
import urllib.request
from pathlib import Path

from stonemark_tiles import config


def download(url: str, dest: Path) -> None:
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
    download(config.PLANETILER_URL, config.PLANETILER_JAR)
    return config.PLANETILER_JAR


def fetch_osm() -> Path:
    download(config.OSM_URL, config.OSM_FILE)
    return config.OSM_FILE
