from pathlib import Path

import rasterio
from rasterio.enums import ColorInterp

from stonemark_tiles.common import cache, config, gdal
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.terrain import dem, raster_tiles, shading

CODE = (Path(__file__), Path(shading.__file__), Path(raster_tiles.__file__))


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
            "-co",
            "BIGTIFF=IF_SAFER",
            str(dem_file),
            str(output),
        ],
    )
    return output


def to_shadows(shade_file: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    with rasterio.open(shade_file) as source:
        profile = source.profile
        profile.update(count=4, dtype="uint8", nodata=None, photometric="RGB", BIGTIFF="IF_SAFER")
        with rasterio.open(output, "w", **profile) as target:
            for _, window in source.block_windows(1):
                shade = source.read(1, window=window)
                valid = source.read_masks(1, window=window) > 0
                target.write(shading.shadow_rgba(shade, valid), window=window)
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
    shade = cache.produce(
        work_dir / "hillshade.tif", [dem_file, *CODE], lambda out: compute(dem_file, out)
    )
    shadows = cache.produce(
        work_dir / "hillshade-shadows.tif", [shade, *CODE], lambda out: to_shadows(shade, out)
    )

    def tiles(out: Path) -> None:
        raster_tiles.to_mbtiles(shadows, out, f"{name}-hillshade")
        raster_tiles.quantize_overviews(out, shading.quantize)

    mbtiles = cache.produce(work_dir / "hillshade.mbtiles", [shadows, *CODE], tiles)
    return cache.produce(
        work_dir / "hillshade.pmtiles",
        [mbtiles, *CODE],
        lambda out: raster_tiles.to_pmtiles(mbtiles, out, pmtiles_bin),
    )
