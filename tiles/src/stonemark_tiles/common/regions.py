import tomllib

import geopandas

from stonemark_tiles.common import boundaries, config, download
from stonemark_tiles.common.areas import Area
from stonemark_tiles.common.bounds import Bounds

REGIONS_FILE = config.TILES_DIR / "regions.toml"


def load() -> dict[str, dict]:
    with REGIONS_FILE.open("rb") as file:
        return tomllib.load(file)


def get(name: str) -> Area:
    values = load()[name]
    work_dir = config.BUILD_DIR / name
    boundary = work_dir / "boundary.gpkg"
    if not boundary.exists():
        osm_file = download.fetch_osm(values["osm"])
        boundaries.extract(osm_file, values["iso"], boundary)
        boundaries.write_poly(boundary, work_dir / "boundary.poly", name)
    west, south, east, north = geopandas.read_file(boundary).total_bounds
    return Area(
        name=name,
        bounds=Bounds(west, south, east, north),
        osm=values["osm"],
        description=values["name"],
    )
