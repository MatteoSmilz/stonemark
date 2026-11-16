from pathlib import Path

PLANETILER_VERSION = "0.10.2"
OSM_REGION = "europe/italy/nord-ovest"

PLANETILER_URL = (
    "https://github.com/onthegomap/planetiler/releases/download/"
    f"v{PLANETILER_VERSION}/planetiler.jar"
)
OSM_URL = f"https://download.geofabrik.de/{OSM_REGION}-latest.osm.pbf"

TILES_DIR = Path(__file__).resolve().parents[3]
DATA_DIR = TILES_DIR / "data"
BUILD_DIR = TILES_DIR / "build"

PLANETILER_JAR = DATA_DIR / f"planetiler-{PLANETILER_VERSION}.jar"
OSM_FILE = DATA_DIR / f"{Path(OSM_REGION).name}.osm.pbf"

DEM_DIR = DATA_DIR / "dem"
TINITALY_DIR = DEM_DIR / "tinitaly"

PMTILES_VERSION = "1.31.2"
PMTILES_URL = (
    "https://github.com/protomaps/go-pmtiles/releases/download/"
    f"v{PMTILES_VERSION}/go-pmtiles_{PMTILES_VERSION}_Linux_x86_64.tar.gz"
)
PMTILES_ARCHIVE = DATA_DIR / f"go-pmtiles-{PMTILES_VERSION}.tar.gz"
PMTILES_BIN = DATA_DIR / f"pmtiles-{PMTILES_VERSION}"

PROFILE_DIR = TILES_DIR / "profile"
PROFILE_BIN = PROFILE_DIR / "build" / "install" / "stonemark-profile" / "bin" / "stonemark-profile"
