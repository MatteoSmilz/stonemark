import json
from pathlib import Path

import geopandas

from stonemark_tiles.common import config, gdal, progress
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.terrain import dem, glaciers, smoothing

INTERVAL_M = 20
INDEX_INTERVAL_M = 100
SMOOTHING_RESOLUTION_M = 20
SMOOTHING_ITERATIONS = 2
SIMPLIFY_M = 1
TILE_SIMPLIFICATION = 4
MIN_RING_LENGTH_M = {"contour": 200, "contour_index": 500}

LAYER_ZOOMS = {
    "contour_index": (11, 12),
    "contour": (13, 13),
}


def smooth(dem_file: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    resolution = str(SMOOTHING_RESOLUTION_M)
    gdal.run(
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
    )
    return output


def smooth_lines(source: Path, output: Path, min_ring_length: float) -> Path:
    output.unlink(missing_ok=True)
    layer = geopandas.list_layers(source)["name"][0]
    lines = geopandas.read_file(source, layer=layer)
    lines = drop_small_rings(lines, min_ring_length)
    lines["geometry"] = lines.geometry.apply(
        smoothing.smooth, iterations=SMOOTHING_ITERATIONS, tolerance=SIMPLIFY_M
    )
    lines.to_file(output, layer=layer, driver="GPKG")
    return output


def drop_small_rings(lines: geopandas.GeoDataFrame, min_length: float) -> geopandas.GeoDataFrame:
    small_ring = lines.geometry.is_closed & (lines.geometry.length < min_length)
    return lines[~small_ring]


def mark_glaciers(source: Path, output: Path, glaciers_file: Path) -> Path:
    output.unlink(missing_ok=True)
    layer = geopandas.list_layers(source)["name"][0]
    lines = geopandas.read_file(source, layer=layer)
    marked = glaciers.split(lines, glaciers.load(glaciers_file, lines.crs))
    marked.to_file(output, layer=layer, driver="GPKG")
    return output


def contour_lines(dem_file: Path, output: Path, interval: int, layer: str) -> Path:
    output.unlink(missing_ok=True)
    gdal.run(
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
    )
    return output


def merge(sources: list[Path], output: Path) -> Path:
    output.unlink(missing_ok=True)
    first, *rest = sources
    gdal.run(["ogr2ogr", "-f", "GPKG", str(output), str(first)])
    for source in rest:
        gdal.run(["ogr2ogr", "-update", str(output), str(source)])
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
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "PMTiles",
            "-dsco",
            f"MINZOOM={minzoom}",
            "-dsco",
            f"MAXZOOM={maxzoom}",
            "-dsco",
            f"SIMPLIFICATION={TILE_SIMPLIFICATION}",
            "-dsco",
            f"CONF={layer_config()}",
            str(output),
            str(source),
        ],
    )
    return output


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    progress.step("curve: modello del terreno")
    dem_file = dem.prepare(name, bounds)
    glaciers_file = glaciers.extract(osm_file, bounds, work_dir / "glaciers.gpkg")
    smoothed_dem = smooth(dem_file, work_dir / "dem-smoothed.vrt")
    progress.step("curve: estrazione con GDAL")
    index = contour_lines(
        smoothed_dem, work_dir / "contours-index.gpkg", INDEX_INTERVAL_M, "contour_index"
    )
    every = contour_lines(smoothed_dem, work_dir / "contours-all.gpkg", INTERVAL_M, "contour")
    progress.step("curve: ammorbidimento")
    rounded = [
        smooth_lines(
            index, work_dir / "contours-index-smooth.gpkg", MIN_RING_LENGTH_M["contour_index"]
        ),
        smooth_lines(every, work_dir / "contours-all-smooth.gpkg", MIN_RING_LENGTH_M["contour"]),
    ]
    progress.step("curve: ghiacciai")
    marked = [
        mark_glaciers(path, work_dir / f"{path.stem}-glacier.gpkg", glaciers_file)
        for path in rounded
    ]
    progress.step("curve: tasselli")
    merged = merge(marked, work_dir / "contours.gpkg")
    output = to_pmtiles(merged, work_dir / "contours.pmtiles")
    progress.step("curve: fatto")
    return output
