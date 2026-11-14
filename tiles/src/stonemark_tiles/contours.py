import json
import subprocess
from pathlib import Path

import geopandas

from stonemark_tiles import config, dem, smoothing
from stonemark_tiles.bounds import Bounds

INTERVAL_M = 20
INDEX_INTERVAL_M = 100
SMOOTHING_RESOLUTION_M = 20
SMOOTHING_ITERATIONS = 2
SIMPLIFY_M = 1

LAYER_ZOOMS = {
    "contour_index": (11, 12),
    "contour": (13, 13),
}


def smooth(dem_file: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    resolution = str(SMOOTHING_RESOLUTION_M)
    subprocess.run(
        [
            "gdal_translate",
            "-of",
            "VRT",
            "-tr",
            resolution,
            resolution,
            "-r",
            "average",
            str(dem_file),
            str(output),
        ],
        check=True,
    )
    return output


def smooth_lines(source: Path, output: Path) -> Path:
    """Arrotonda gli angoli delle curve di un GeoPackage (un layer)."""
    output.unlink(missing_ok=True)
    layer = geopandas.list_layers(source)["name"][0]
    lines = geopandas.read_file(source, layer=layer)
    lines["geometry"] = lines.geometry.apply(
        smoothing.smooth, iterations=SMOOTHING_ITERATIONS, tolerance=SIMPLIFY_M
    )
    lines.to_file(output, layer=layer, driver="GPKG")
    return output


def contour_lines(dem_file: Path, output: Path, interval: int, layer: str) -> Path:
    output.unlink(missing_ok=True)
    subprocess.run(
        [
            "gdal_contour",
            "-f",
            "GPKG",
            "-i",
            str(interval),
            "-a",
            "ele",
            "-nln",
            layer,
            str(dem_file),
            str(output),
        ],
        check=True,
    )
    return output


def merge(sources: list[Path], output: Path) -> Path:
    output.unlink(missing_ok=True)
    first, *rest = sources
    subprocess.run(["ogr2ogr", "-f", "GPKG", str(output), str(first)], check=True)
    for source in rest:
        subprocess.run(["ogr2ogr", "-update", str(output), str(source)], check=True)
    return output


def layer_config() -> str:
    conf = {
        layer: {"minzoom": minzoom, "maxzoom": maxzoom}
        for layer, (minzoom, maxzoom) in LAYER_ZOOMS.items()
    }
    return json.dumps(conf)


def to_pmtiles(source: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    minzoom = min(zooms[0] for zooms in LAYER_ZOOMS.values())
    maxzoom = max(zooms[1] for zooms in LAYER_ZOOMS.values())
    subprocess.run(
        [
            "ogr2ogr",
            "-f",
            "PMTiles",
            "-dsco",
            f"MINZOOM={minzoom}",
            "-dsco",
            f"MAXZOOM={maxzoom}",
            "-dsco",
            f"CONF={layer_config()}",
            str(output),
            str(source),
        ],
        check=True,
    )
    return output


def build(name: str, bounds: Bounds) -> Path:
    work_dir = config.BUILD_DIR / name
    dem_file = dem.prepare(name, bounds)
    smoothed_dem = smooth(dem_file, work_dir / "dem-smoothed.vrt")
    index = contour_lines(
        smoothed_dem, work_dir / "contours-index.gpkg", INDEX_INTERVAL_M, "contour_index"
    )
    every = contour_lines(smoothed_dem, work_dir / "contours-all.gpkg", INTERVAL_M, "contour")
    rounded = [
        smooth_lines(index, work_dir / "contours-index-smooth.gpkg"),
        smooth_lines(every, work_dir / "contours-all-smooth.gpkg"),
    ]
    merged = merge(rounded, work_dir / "contours.gpkg")
    return to_pmtiles(merged, work_dir / "contours.pmtiles")
