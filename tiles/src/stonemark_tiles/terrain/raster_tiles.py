import io
import sqlite3
from collections.abc import Callable
from pathlib import Path

import numpy as np
from PIL import Image

from stonemark_tiles.common import gdal, progress

WEBP_QUALITY = 80
WEBP_ALPHA_QUALITY = 100
WEBP_METHOD = 4
PROGRESS_EVERY = 100
OVERVIEW_FACTORS = ["2", "4", "8", "16", "32", "64"]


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
        ["gdaladdo", "-r", "average", str(output), *OVERVIEW_FACTORS],
    )
    return output


def to_pmtiles(mbtiles: Path, output: Path, pmtiles_bin: Path) -> Path:
    output.unlink(missing_ok=True)
    gdal.run(
        [str(pmtiles_bin), "convert", str(mbtiles), str(output)],
    )
    return output


def quantize_overviews(mbtiles: Path, quantize: Callable[[np.ndarray], np.ndarray]) -> int:
    with sqlite3.connect(mbtiles) as db:
        max_zoom = db.execute("SELECT max(zoom_level) FROM tiles").fetchone()[0]
        keys = db.execute(
            "SELECT zoom_level, tile_column, tile_row FROM tiles WHERE zoom_level < ?", (max_zoom,)
        ).fetchall()
        tiles_is_table = (
            db.execute("SELECT type FROM sqlite_master WHERE name = 'tiles'").fetchone()[0]
            == "table"
        )
        for done, key in enumerate(keys, start=1):
            data = db.execute(
                "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
                key,
            ).fetchone()[0]
            write_tile(db, key, requantize(data, quantize), tiles_is_table)
            if done % PROGRESS_EVERY == 0 or done == len(keys):
                progress.note(f"ombreggiatura: arrotondati {done} tasselli su {len(keys)}")
    return len(keys)


def requantize(data: bytes, quantize: Callable[[np.ndarray], np.ndarray]) -> bytes:
    pixels = np.array(Image.open(io.BytesIO(data)).convert("RGBA"))
    pixels[..., 3] = quantize(pixels[..., 3])
    buffer = io.BytesIO()
    Image.fromarray(pixels, "RGBA").save(
        buffer, "WEBP", quality=WEBP_QUALITY, alpha_quality=WEBP_ALPHA_QUALITY, method=WEBP_METHOD
    )
    return buffer.getvalue()


def write_tile(db: sqlite3.Connection, key: tuple, data: bytes, tiles_is_table: bool) -> None:
    if tiles_is_table:
        db.execute(
            "UPDATE tiles SET tile_data = ? WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
            (data, *key),
        )
    else:
        db.execute(
            "UPDATE images SET tile_data = ? WHERE tile_id = "
            "(SELECT tile_id FROM map WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?)",
            (data, *key),
        )
