"""Versioni, indirizzi e percorsi condivisi dalla pipeline cartografica."""

from pathlib import Path

PLANETILER_VERSION = "0.10.2"
OSM_REGION = "europe/italy/nord-ovest"

PLANETILER_URL = (
    "https://github.com/onthegomap/planetiler/releases/download/"
    f"v{PLANETILER_VERSION}/planetiler.jar"
)
OSM_URL = f"https://download.geofabrik.de/{OSM_REGION}-latest.osm.pbf"

TILES_DIR = Path(__file__).resolve().parents[2]
DATA_DIR = TILES_DIR / "data"
BUILD_DIR = TILES_DIR / "build"

PLANETILER_JAR = DATA_DIR / f"planetiler-{PLANETILER_VERSION}.jar"
OSM_FILE = DATA_DIR / f"{Path(OSM_REGION).name}.osm.pbf"
