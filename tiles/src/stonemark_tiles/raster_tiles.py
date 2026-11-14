import subprocess
from pathlib import Path


def with_transparency(source: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    subprocess.run(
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
        check=True,
    )
    return output


def to_mbtiles(source: Path, output: Path, name: str) -> Path:
    rgba = with_transparency(source, output.with_suffix(".rgba.vrt"))
    output.unlink(missing_ok=True)
    subprocess.run(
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
        check=True,
    )
    subprocess.run(["gdaladdo", "-r", "average", str(output)], check=True)
    return output


def to_pmtiles(mbtiles: Path, output: Path, pmtiles_bin: Path) -> Path:
    output.unlink(missing_ok=True)
    subprocess.run([str(pmtiles_bin), "convert", str(mbtiles), str(output)], check=True)
    return output
