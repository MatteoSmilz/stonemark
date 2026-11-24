import math
import urllib.error
import zipfile
from pathlib import Path

from pyproj import Transformer

from stonemark_tiles.common import config, download
from stonemark_tiles.common.bounds import Bounds

BASE_URL = "https://tinitaly.pi.ingv.it/data_1.1"
TILE_SIZE_KM = 50
EAST_ZONE_KM = 1000
MISSING_FILE = config.TINITALY_DIR / "missing.txt"

_TO_UTM = Transformer.from_crs("EPSG:4326", "EPSG:32632", always_xy=True)


def tile_name(south_km: int, west_km: int) -> str:
    south = south_km // 10
    if west_km < EAST_ZONE_KM:
        return f"w{south}{west_km // 10:02d}_s10"
    if west_km == EAST_ZONE_KM:
        return f"w{south}10_s10"
    return f"e{south}{(west_km - EAST_ZONE_KM) // 10:02d}_s10"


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


def _missing() -> set[str]:
    if not MISSING_FILE.exists():
        return set()
    return set(MISSING_FILE.read_text().split())


def _remember_missing(name: str) -> None:
    MISSING_FILE.parent.mkdir(parents=True, exist_ok=True)
    with MISSING_FILE.open("a") as file:
        file.write(f"{name}\n")


def _fetch_tile(name: str) -> bool:
    archive = config.TINITALY_DIR / f"{name}.zip"
    try:
        download.download(tile_url(name), archive)
    except urllib.error.HTTPError as error:
        if error.code == 404:
            print(f"Riquadro {name} non disponibile (probabilmente solo mare): annotato e saltato")
            _remember_missing(name)
            return False
        raise
    extract_tif(archive, config.TINITALY_DIR / f"{name}.tif")
    archive.unlink()
    return True


def ensure_tiles(bounds: Bounds) -> list[Path]:
    paths = []
    missing = _missing()
    for name in tile_names(bounds):
        if name in missing:
            continue
        path = config.TINITALY_DIR / f"{name}.tif"
        if path.exists() or _fetch_tile(name):
            paths.append(path)
    if not paths:
        raise SystemExit("Nessun riquadro TINITALY disponibile per quest'area")
    return paths
