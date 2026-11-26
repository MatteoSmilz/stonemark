import json
import os
import subprocess
from pathlib import Path

import geopandas
import pyogrio

from stonemark_tiles.common import cache, config, gdal, progress
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.osm import profile
from stonemark_tiles.terrain import dem, glaciers, smoothing

INTERVAL_M = 20
INDEX_INTERVAL_M = 100
SMOOTHING_RESOLUTION_M = 20
SMOOTHING_ITERATIONS = 2
SIMPLIFY_M = 1
MIN_RING_LENGTH_M = {"contour": 200, "contour_index": 500}
CHUNK_FEATURES = 100_000
PHASES = 4
CODE = (Path(__file__), Path(glaciers.__file__), Path(smoothing.__file__))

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


def drop_small_rings(lines: geopandas.GeoDataFrame, min_length: float) -> geopandas.GeoDataFrame:
    small_ring = lines.geometry.is_closed & (lines.geometry.length < min_length)
    return lines[~small_ring]


def refine(
    source: Path, output: Path, min_ring_length: float, glacier_areas: geopandas.GeoDataFrame
) -> Path:
    output.unlink(missing_ok=True)
    layer = geopandas.list_layers(source)["name"][0]
    total = pyogrio.read_info(source, layer=layer)["features"]
    for start in range(0, total, CHUNK_FEATURES):
        lines = geopandas.read_file(source, layer=layer, rows=slice(start, start + CHUNK_FEATURES))
        lines = drop_small_rings(lines, min_ring_length)
        lines["geometry"] = lines.geometry.apply(
            smoothing.smooth, iterations=SMOOTHING_ITERATIONS, tolerance=SIMPLIFY_M
        )
        marked = glaciers.split(lines, glacier_areas)
        marked.to_file(output, layer=layer, driver="GPKG", mode="a" if start else "w")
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
    gdal.run(["ogr2ogr", "-f", "GPKG", "-t_srs", "EPSG:4326", str(output), str(first)])
    for source in rest:
        gdal.run(["ogr2ogr", "-update", "-t_srs", "EPSG:4326", str(output), str(source)])
    return output


def layer_config() -> str:
    conf = {
        layer: {"minzoom": minzoom, "maxzoom": maxzoom}
        for layer, (minzoom, maxzoom) in LAYER_ZOOMS.items()
    }
    return json.dumps(conf)


def to_pmtiles(source: Path, output: Path) -> Path:
    """I tasselli delle curve, scritti da Planetiler con il profilo delle curve."""
    minzoom = min(zooms[0] for zooms in LAYER_ZOOMS.values())
    maxzoom = max(zooms[1] for zooms in LAYER_ZOOMS.values())
    subprocess.run(
        [
            str(profile.install_profile()),
            "--profile=contours",
            f"--contours-path={source}",
            f"--output={output}",
            f"--minzoom={minzoom}",
            f"--maxzoom={maxzoom}",
            "--force",
        ],
        cwd=config.TILES_DIR,
        env={**os.environ, "JAVA_OPTS": profile.JAVA_MEMORY},
        check=True,
        stdout=progress.output(),
        stderr=subprocess.STDOUT,
    )
    return output


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    progress.phase("curve: modello del terreno")
    dem_file = dem.prepare(name, bounds)
    glaciers_file = cache.produce(
        work_dir / "glaciers.gpkg",
        [osm_file, *CODE],
        lambda out: glaciers.extract(osm_file, bounds, out),
    )
    smoothed_dem = smooth(dem_file, work_dir / "dem-smoothed.vrt")

    progress.phase("curve: estrazione con GDAL")
    index = cache.produce(
        work_dir / "contours-index.gpkg",
        [dem_file, *CODE],
        lambda out: contour_lines(smoothed_dem, out, INDEX_INTERVAL_M, "contour_index"),
    )
    every = cache.produce(
        work_dir / "contours-all.gpkg",
        [dem_file, *CODE],
        lambda out: contour_lines(smoothed_dem, out, INTERVAL_M, "contour"),
    )

    progress.phase("curve: ammorbidimento e ghiacciai")

    def refined(source: Path, output: Path, kind: str) -> Path:
        def make(out: Path) -> None:
            areas = glaciers.load(glaciers_file, pyogrio.read_info(source)["crs"])
            refine(source, out, MIN_RING_LENGTH_M[kind], areas)

        return cache.produce(output, [source, glaciers_file, *CODE], make)

    refined_files = [
        refined(index, work_dir / "contours-index-refined.gpkg", "contour_index"),
        refined(every, work_dir / "contours-all-refined.gpkg", "contour"),
    ]

    progress.phase("curve: tasselli")
    merged = cache.produce(
        work_dir / "contours.gpkg", [*refined_files, *CODE], lambda out: merge(refined_files, out)
    )
    return cache.produce(
        work_dir / "contours.pmtiles",
        [merged, config.PROFILE_BIN, *CODE],
        lambda out: to_pmtiles(merged, out),
    )
