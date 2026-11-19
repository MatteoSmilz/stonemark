from pathlib import Path

import geopandas

from stonemark_tiles.common import config
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.osm.built_areas import extract, write_wkt

HARD_TERRAIN = "natural IN ('bare_rock', 'scree', 'shingle', 'glacier')"


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    areas = extract(osm_file, bounds, HARD_TERRAIN, work_dir / "hard-terrain.gpkg")
    return write_wkt(geopandas.read_file(areas).geometry, work_dir / "hard-terrain.wkt")
