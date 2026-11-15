from pathlib import Path

from stonemark_tiles import gdal


def with_transparency(source: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    gdal.run(
        [
            "gdal_translate",
            "-of",
            "VRT",
            "-b",
            "1",
            "-b",
            "1",
            "-b",
            "1",
            "-b",
            "mask",
            "-colorinterp",
            "red,green,blue,alpha",
            str(source),
            str(output),
        ],
    )
    return output


def to_mbtiles(source: Path, output: Path, name: str) -> Path:
    rgba = with_transparency(source, output.with_suffix(".rgba.vrt"))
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
            f"NAME={name}",
            str(rgba),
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
