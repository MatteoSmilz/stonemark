from pathlib import Path

import geopandas

from stonemark_tiles.common import config, gdal
from stonemark_tiles.common.bounds import Bounds

BUFFER_METERS = 50
MARGIN_DEGREES = 0.02
METRIC_CRS = "EPSG:32632"


def extract(osm_file: Path, bounds: Bounds, output: Path) -> Path:
    area = bounds.expanded(MARGIN_DEGREES)
    output.unlink(missing_ok=True)
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "GPKG",
            "-spat",
            str(area.west),
            str(area.south),
            str(area.east),
            str(area.north),
            "-where",
            "landuse = 'residential'",
            "-nln",
            "residential",
            str(output),
            str(osm_file),
            "multipolygons",
        ]
    )
    return output


def to_wkt(source: Path, output: Path) -> Path:
    areas = geopandas.read_file(source)
    lines = []
    if not areas.empty:
        buffered = areas.to_crs(METRIC_CRS).buffer(BUFFER_METERS).to_crs("EPSG:4326")
        lines = [f"{geometry.wkt}\n" for geometry in buffered if not geometry.is_empty]
    output.write_text("".join(lines))
    return output


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    areas = extract(osm_file, bounds, work_dir / "residential.gpkg")
    return to_wkt(areas, work_dir / "residential.wkt")
