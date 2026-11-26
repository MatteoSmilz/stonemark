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


def fetch_osm(region: str) -> Path:
    from stonemark_tiles.osm import extracts

    if region in extracts.load():
        return extracts.build(region)
    path = config.osm_file(region)
    download(config.osm_url(region), path)
    return path


def fetch_water_polygons() -> Path:
    download(config.WATER_POLYGONS_URL, config.WATER_POLYGONS_FILE)
    return config.WATER_POLYGONS_FILE


def fetch_geofabrik(path: str) -> Path:
    output = config.DATA_DIR / "geofabrik" / f"{path.replace('/', '-')}.osm.pbf"
    download(f"{config.GEOFABRIK_URL}/{path}-latest.osm.pbf", output)
    return output
