from pathlib import Path

import geopandas

from stonemark_tiles.common import cache, config
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.osm import built_areas
from stonemark_tiles.osm.built_areas import extract, write_wkt

HARD_TERRAIN = "natural IN ('bare_rock', 'scree', 'shingle', 'glacier')"


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    """Prepara build/<name>/hard-terrain.wkt per il profilo."""
    work_dir = config.BUILD_DIR / name
    output = work_dir / "hard-terrain.wkt"
    if cache.is_fresh(output, osm_file, Path(__file__), Path(built_areas.__file__)):
        return output
    areas = extract(osm_file, bounds, HARD_TERRAIN, work_dir / "hard-terrain.gpkg")
    with cache.completed(output) as temporary:
        write_wkt(geopandas.read_file(areas).geometry, temporary)
    return output
