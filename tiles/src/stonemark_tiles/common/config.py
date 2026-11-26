from pathlib import Path

TILES_DIR = Path(__file__).resolve().parents[3]
DATA_DIR = TILES_DIR / "data"
BUILD_DIR = TILES_DIR / "build"

GEOFABRIK_ITALY = "https://download.geofabrik.de/europe/italy"
ITALY_OSM_URL = "https://download.geofabrik.de/europe/italy-latest.osm.pbf"
GEOFABRIK_URL = "https://download.geofabrik.de"


def osm_url(region: str) -> str:
    """L'indirizzo dell'estratto Geofabrik: una macroarea, oppure "italia" per tutta l'Italia."""
    if region == "italia":
        return ITALY_OSM_URL
    return f"{GEOFABRIK_ITALY}/{region}-latest.osm.pbf"


def osm_file(region: str) -> Path:
    return DATA_DIR / f"{region}.osm.pbf"


WATER_POLYGONS_URL = "https://osmdata.openstreetmap.de/download/water-polygons-split-4326.zip"
WATER_POLYGONS_FILE = DATA_DIR / "water-polygons-split-4326.zip"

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
