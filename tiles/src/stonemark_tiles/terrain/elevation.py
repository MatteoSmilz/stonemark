import io
import math
import os
import sqlite3
from multiprocessing import Pool
from pathlib import Path

import numpy as np
import rasterio
from PIL import Image
from rasterio.windows import Window

from stonemark_tiles.common import cache, config, gdal, progress
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.terrain import dem, raster_tiles

CODE = (Path(__file__), Path(raster_tiles.__file__))

MIN_ZOOM = 4
MAX_ZOOM = 13
TILE_SIZE = 256
NODATA = -32768.0
WEBP_METHOD = 4
PROGRESS_EVERY = 1000

HALF_WORLD = 20037508.342789244
WORLD = 2 * HALF_WORLD


def encode(heights: np.ndarray, valid: np.ndarray) -> np.ndarray:
    value = np.rint((heights.astype(np.float64) + 10000) * 10)
    value = np.clip(value, 0, 2**24 - 1).astype(np.uint32)
    value[~valid] = 0
    channels = [(value >> 16) & 255, (value >> 8) & 255, value & 255]
    return np.stack(channels, axis=-1).astype(np.uint8)


def decode(rgb: np.ndarray) -> np.ndarray:
    r, g, b = (rgb[..., i].astype(np.float64) for i in range(3))
    return -10000 + (r * 65536 + g * 256 + b) * 0.1


def tile_range(bounds: Bounds, zoom: int) -> tuple[int, int, int, int]:
    n = 2**zoom

    def column(lon: float) -> int:
        return min(int((lon + 180) / 360 * n), n - 1)

    def row(lat: float) -> int:
        y = (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n
        return min(max(int(y), 0), n - 1)

    return column(bounds.west), row(bounds.north), column(bounds.east), row(bounds.south)


def tile_extent(x0: int, y0: int, x1: int, y1: int, zoom: int) -> tuple[float, float, float, float]:
    size = WORLD / 2**zoom
    return (
        -HALF_WORLD + x0 * size,
        HALF_WORLD - (y1 + 1) * size,
        -HALF_WORLD + (x1 + 1) * size,
        HALF_WORLD - y0 * size,
    )


def warp(source: Path, output: Path, bounds: Bounds, zoom: int) -> Path:
    output.unlink(missing_ok=True)
    west, south, east, north = tile_extent(*tile_range(bounds, zoom), zoom)
    resolution = WORLD / 2**zoom / TILE_SIZE
    gdal.run(
        [
            "gdalwarp",
            "-t_srs",
            "EPSG:3857",
            "-te",
            str(west),
            str(south),
            str(east),
            str(north),
            "-tr",
            str(resolution),
            str(resolution),
            "-r",
            "average",
            "-ot",
            "Float32",
            "-dstnodata",
            str(NODATA),
            "-multi",
            "-wo",
            "NUM_THREADS=ALL_CPUS",
            "-co",
            "TILED=YES",
            "-co",
            "COMPRESS=DEFLATE",
            "-co",
            "PREDICTOR=3",
            "-co",
            "BIGTIFF=IF_SAFER",
            str(source),
            str(output),
        ],
    )
    return output


_datasets: dict[str, rasterio.DatasetReader] = {}


def render(job: tuple[str, int, int, int, int, int]) -> tuple[int, int, int, bytes | None]:
    path, zoom, x, y, x0, y0 = job
    if path not in _datasets:
        _datasets[path] = rasterio.open(path)
    window = Window((x - x0) * TILE_SIZE, (y - y0) * TILE_SIZE, TILE_SIZE, TILE_SIZE)
    heights = _datasets[path].read(1, window=window, masked=True)
    valid = ~np.ma.getmaskarray(heights)
    if not valid.any():
        return zoom, x, y, None
    buffer = io.BytesIO()
    pixels = encode(heights.filled(0), valid)
    Image.fromarray(pixels, "RGB").save(buffer, "WEBP", lossless=True, method=WEBP_METHOD)
    return zoom, x, y, buffer.getvalue()


def to_mbtiles(rasters: dict[int, Path], bounds: Bounds, output: Path, name: str) -> Path:
    output.unlink(missing_ok=True)
    jobs = []
    for zoom, path in rasters.items():
        x0, y0, x1, y1 = tile_range(bounds, zoom)
        jobs += [
            (str(path), zoom, x, y, x0, y0) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)
        ]
    metadata = {
        "name": name,
        "format": "webp",
        "type": "baselayer",
        "minzoom": str(MIN_ZOOM),
        "maxzoom": str(MAX_ZOOM),
        "bounds": f"{bounds.west},{bounds.south},{bounds.east},{bounds.north}",
        "description": "Quota del terreno, Terrain-RGB: -10000 + (R*65536 + G*256 + B) * 0.1 m",
    }
    db = sqlite3.connect(output)
    try:
        db.execute("CREATE TABLE metadata (name TEXT, value TEXT)")
        db.execute(
            "CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER,"
            " tile_row INTEGER, tile_data BLOB)"
        )
        db.executemany("INSERT INTO metadata VALUES (?, ?)", metadata.items())
        written = 0
        with Pool(os.cpu_count()) as pool:
            results = pool.imap_unordered(render, jobs, chunksize=64)
            for done, (zoom, x, y, data) in enumerate(results, start=1):
                if data is not None:
                    row = 2**zoom - 1 - y
                    db.execute("INSERT INTO tiles VALUES (?, ?, ?, ?)", (zoom, x, row, data))
                    written += 1
                if done % PROGRESS_EVERY == 0 or done == len(jobs):
                    progress.note(f"terreno: {done} tasselli su {len(jobs)}, {written} con dati")
        db.execute("CREATE UNIQUE INDEX tile_index ON tiles (zoom_level, tile_column, tile_row)")
        db.commit()
    finally:
        db.close()
    return output


def build(name: str, bounds: Bounds, pmtiles_bin: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    dem_file = dem.prepare(name, bounds)
    rasters: dict[int, Path] = {}
    source = dem_file
    for zoom in range(MAX_ZOOM, MIN_ZOOM - 1, -1):
        rasters[zoom] = cache.produce(
            work_dir / f"elevation-z{zoom}.tif",
            [source, *CODE],
            lambda out, source=source, zoom=zoom: warp(source, out, bounds, zoom),
        )
        source = rasters[zoom]
    mbtiles = cache.produce(
        work_dir / "elevation.mbtiles",
        [*rasters.values(), *CODE],
        lambda out: to_mbtiles(rasters, bounds, out, f"{name}-elevation"),
    )
    return cache.produce(
        work_dir / "elevation.pmtiles",
        [mbtiles, *CODE],
        lambda out: raster_tiles.to_pmtiles(mbtiles, out, pmtiles_bin),
    )
