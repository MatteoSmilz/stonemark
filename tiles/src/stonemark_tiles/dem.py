import subprocess
from pathlib import Path

from stonemark_tiles import config
from stonemark_tiles.bounds import Bounds

NODATA = -9999
FILL_VALUE = 0
MARGIN_DEGREES = 0.02


def find_tiles(directory: Path) -> list[Path]:
    """I riquadri GeoTIFF presenti in una cartella."""
    tiles = sorted(directory.glob("*.tif"))
    if not tiles:
        raise FileNotFoundError(f"nessun file .tif in {directory}")
    return tiles


def build_mosaic(tiles: list[Path], output: Path) -> Path:
    output.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            "gdalbuildvrt",
            "-overwrite",
            "-srcnodata",
            str(FILL_VALUE),
            "-vrtnodata",
            str(NODATA),
            str(output),
            *(str(tile) for tile in tiles),
        ],
        check=True,
    )
    return output


def crop(source: Path, bounds: Bounds, output: Path) -> Path:
    area = bounds.expanded(MARGIN_DEGREES)
    output.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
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
        ],
        check=True,
    )
    return output


def prepare(name: str, bounds: Bounds) -> Path:
    work_dir = config.BUILD_DIR / name
    tiles = find_tiles(config.TINITALY_DIR)
    mosaic = build_mosaic(tiles, work_dir / "dem-mosaic.vrt")
    return crop(mosaic, bounds, work_dir / "dem.tif")
