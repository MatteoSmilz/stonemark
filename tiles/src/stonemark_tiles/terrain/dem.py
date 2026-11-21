from pathlib import Path

import geopandas

from stonemark_tiles.common import config, gdal
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.terrain import tinitaly

NODATA = -9999
FILL_VALUE = 0
MARGIN_DEGREES = 0.02
METRIC_CRS = "EPSG:32632"
BOUNDARY_MARGIN_M = 1000


def build_mosaic(tiles: list[Path], output: Path) -> Path:
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "gdalbuildvrt",
            "-overwrite",
            "-srcnodata",
            str(FILL_VALUE),
            "-vrtnodata",
            str(NODATA),
            str(output),
            *(str(tile) for tile in tiles),
        ]
    )
    return output


def crop(source: Path, bounds: Bounds, output: Path) -> Path:
    area = bounds.expanded(MARGIN_DEGREES)
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "gdalwarp",
            "-overwrite",
            "-te_srs",
            "EPSG:4326",
            "-te",
            str(area.west),
            str(area.south),
            str(area.east),
            str(area.north),
            "-dstnodata",
            str(NODATA),
            "-co",
            "COMPRESS=DEFLATE",
            "-co",
            "TILED=YES",
            str(source),
            str(output),
        ]
    )
    return output


def crop_to_boundary(source: Path, boundary: Path, output: Path) -> Path:
    cutline = output.parent / "dem-cutline.gpkg"
    cutline.unlink(missing_ok=True)
    shape = geopandas.read_file(boundary).to_crs(METRIC_CRS)
    shape.geometry = shape.buffer(BOUNDARY_MARGIN_M)
    shape.to_file(cutline, driver="GPKG")
    gdal.run(
        [
            "gdalwarp",
            "-overwrite",
            "-cutline",
            str(cutline),
            "-crop_to_cutline",
            "-dstnodata",
            str(NODATA),
            "-co",
            "COMPRESS=DEFLATE",
            "-co",
            "TILED=YES",
            str(source),
            str(output),
        ]
    )
    return output


def prepare(name: str, bounds: Bounds) -> Path:
    work_dir = config.BUILD_DIR / name
    tiles = tinitaly.ensure_tiles(bounds.expanded(MARGIN_DEGREES))
    mosaic = build_mosaic(tiles, work_dir / "dem-mosaic.vrt")
    boundary = work_dir / "boundary.gpkg"
    if boundary.exists():
        return crop_to_boundary(mosaic, boundary, work_dir / "dem.tif")
    return crop(mosaic, bounds, work_dir / "dem.tif")
