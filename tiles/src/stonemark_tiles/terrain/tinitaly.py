import math
import urllib.error
import zipfile
from pathlib import Path

from pyproj import Transformer

from stonemark_tiles.common import config, download
from stonemark_tiles.common.bounds import Bounds

BASE_URL = "https://tinitaly.pi.ingv.it/data_1.1"
TILE_SIZE_KM = 50
MAX_EASTING_KM = 1000

_TO_UTM = Transformer.from_crs("EPSG:4326", "EPSG:32632", always_xy=True)


def tile_name(south_km: int, west_km: int) -> str:
    """Il nome del riquadro con questi bordi sud e ovest, in km."""
    return f"w{south_km // 10}{west_km // 10:02d}_s10"


def tile_url(name: str) -> str:
    """L'indirizzo dello zip di un riquadro."""
    return f"{BASE_URL}/{name}/{name}.zip"


def _tile_starts(min_km: float, max_km: float) -> range:
    first = math.floor(min_km / TILE_SIZE_KM) * TILE_SIZE_KM
    last = math.floor(max_km / TILE_SIZE_KM) * TILE_SIZE_KM
    return range(first, last + 1, TILE_SIZE_KM)


def tile_names(bounds: Bounds) -> list[str]:
    corners = [
        (bounds.west, bounds.south),
        (bounds.west, bounds.north),
        (bounds.east, bounds.south),
        (bounds.east, bounds.north),
    ]
    eastings, northings = zip(*(_TO_UTM.transform(lon, lat) for lon, lat in corners))
    if max(eastings) / 1000 >= MAX_EASTING_KM:
        raise SystemExit(f"L'area arriva oltre {MAX_EASTING_KM} km di est (UTM 32N): ")
    return sorted(
        tile_name(south, west)
        for south in _tile_starts(min(northings) / 1000, max(northings) / 1000)
        for west in _tile_starts(min(eastings) / 1000, max(eastings) / 1000)
    )


def extract_tif(archive: Path, dest: Path) -> None:
    partial = dest.with_suffix(dest.suffix + ".part")
    with zipfile.ZipFile(archive) as zip_file:
        members = [name for name in zip_file.namelist() if name.lower().endswith(".tif")]
        if len(members) != 1:
            raise FileNotFoundError(f"atteso un solo .tif in {archive.name}, trovati: {members}")
        with zip_file.open(members[0]) as source, partial.open("wb") as out:
            out.write(source.read())
    partial.rename(dest)


def _fetch_tile(name: str) -> bool:
    archive = config.TINITALY_DIR / f"{name}.zip"
    try:
        download.download(tile_url(name), archive)
    except urllib.error.HTTPError as error:
        if error.code == 404:
            print(f"Riquadro {name} non disponibile (probabilmente solo mare): saltato")
            return False
        raise
    extract_tif(archive, config.TINITALY_DIR / f"{name}.tif")
    archive.unlink()
    return True


def ensure_tiles(bounds: Bounds) -> list[Path]:
    paths = []
    for name in tile_names(bounds):
        path = config.TINITALY_DIR / f"{name}.tif"
        if path.exists() or _fetch_tile(name):
            paths.append(path)
    if not paths:
        raise SystemExit("Nessun riquadro TINITALY disponibile per quest'area")
    return paths
