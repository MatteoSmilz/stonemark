import subprocess
from pathlib import Path

from stonemark_tiles import config, dem, raster_tiles
from stonemark_tiles.bounds import Bounds


def compute(dem_file: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    subprocess.run(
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
        check=True,
    )
    return output


def build(name: str, bounds: Bounds, pmtiles_bin: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    dem_file = dem.prepare(name, bounds)
    shade = compute(dem_file, work_dir / "hillshade.tif")
    mbtiles = raster_tiles.to_mbtiles(shade, work_dir / "hillshade.mbtiles", f"{name}-hillshade")
    return raster_tiles.to_pmtiles(mbtiles, work_dir / "hillshade.pmtiles", pmtiles_bin)
