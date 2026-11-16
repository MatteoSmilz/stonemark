from pathlib import Path

import rasterio
from rasterio.enums import ColorInterp

from stonemark_tiles.common import config, gdal
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.terrain import dem, raster_tiles, shading


def compute(dem_file: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    gdal.run(
        [
            "gdaldem",
            "hillshade",
            "-multidirectional",
            "-compute_edges",
            "-co",
            "COMPRESS=DEFLATE",
            "-co",
            "TILED=YES",
            str(dem_file),
            str(output),
        ],
    )
    return output


def to_shadows(shade_file: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    with rasterio.open(shade_file) as source:
        shade = source.read(1)
        valid = source.read_masks(1) > 0
        profile = source.profile

    profile.update(count=4, dtype="uint8", nodata=None, photometric="RGB")
    with rasterio.open(output, "w", **profile) as target:
        target.write(shading.shadow_rgba(shade, valid))
        target.colorinterp = [
            ColorInterp.red,
            ColorInterp.green,
            ColorInterp.blue,
            ColorInterp.alpha,
        ]
    return output


def build(name: str, bounds: Bounds, pmtiles_bin: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    dem_file = dem.prepare(name, bounds)
    shade = compute(dem_file, work_dir / "hillshade.tif")
    shadows = to_shadows(shade, work_dir / "hillshade-shadows.tif")
    mbtiles = raster_tiles.to_mbtiles(shadows, work_dir / "hillshade.mbtiles", f"{name}-hillshade")
    return raster_tiles.to_pmtiles(mbtiles, work_dir / "hillshade.pmtiles", pmtiles_bin)
