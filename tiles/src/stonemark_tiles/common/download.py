import os
import shutil
import tarfile
import urllib.request
from pathlib import Path

from stonemark_tiles.common import config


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


def extract_executable(archive: Path, member: str, dest: Path) -> None:
    partial = dest.with_suffix(dest.suffix + ".part")
    with tarfile.open(archive) as tar:
        source = tar.extractfile(member)
        if source is None:
            raise FileNotFoundError(f"{member} non è un file in {archive}")
        with source, partial.open("wb") as out:
            shutil.copyfileobj(source, out)
    os.chmod(partial, 0o755)
    partial.rename(dest)


def fetch_pmtiles() -> Path:
    if not config.PMTILES_BIN.exists():
        download(config.PMTILES_URL, config.PMTILES_ARCHIVE)
        extract_executable(config.PMTILES_ARCHIVE, "pmtiles", config.PMTILES_BIN)
    return config.PMTILES_BIN
