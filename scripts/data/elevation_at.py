import io
import math
import sqlite3
import sys
from pathlib import Path

import numpy as np
from PIL import Image

from stonemark_tiles.terrain.elevation import MAX_ZOOM, TILE_SIZE, decode


def main(area: str, lat: float, lon: float) -> None:
    mbtiles = Path("tiles/build") / area / "elevation.mbtiles"
    n = 2**MAX_ZOOM
    fx = (lon + 180) / 360 * n
    fy = (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n
    x, y = int(fx), int(fy)
    px, py = int((fx - x) * TILE_SIZE), int((fy - y) * TILE_SIZE)
    with sqlite3.connect(mbtiles) as db:
        found = db.execute(
            "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
            (MAX_ZOOM, x, n - 1 - y),
        ).fetchone()
    if found is None:
        sys.exit("Nessun tassello in quel punto")
    rgb = np.array(Image.open(io.BytesIO(found[0])).convert("RGB"))
    print(f"{decode(rgb[py, px]):.1f} m  (tassello {MAX_ZOOM}/{x}/{y}, pixel {px},{py})")


if __name__ == "__main__":
    main(sys.argv[1], float(sys.argv[2]), float(sys.argv[3]))
