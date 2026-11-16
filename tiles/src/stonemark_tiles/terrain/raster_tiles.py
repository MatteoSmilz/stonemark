from pathlib import Path

from stonemark_tiles.common import gdal


def to_mbtiles(source: Path, output: Path, name: str) -> Path:
    output.unlink(missing_ok=True)
    gdal.run(
        [
            "gdal_translate",
            "-of",
            "MBTiles",
            "-co",
            "TILE_FORMAT=WEBP",
            "-co",
            "QUALITY=80",
            "-co",
            "RESAMPLING=BILINEAR",
            "-co",
            "ZOOM_LEVEL_STRATEGY=UPPER",
            "-co",
            f"NAME={name}",
            str(source),
            str(output),
        ],
    )
    gdal.run(
        ["gdaladdo", "-r", "average", str(output)],
    )
    return output


def to_pmtiles(mbtiles: Path, output: Path, pmtiles_bin: Path) -> Path:
    output.unlink(missing_ok=True)
    gdal.run(
        [str(pmtiles_bin), "convert", str(mbtiles), str(output)],
    )
    return output
