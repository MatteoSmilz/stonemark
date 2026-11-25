import hashlib
import json
import math
from datetime import date
from pathlib import Path

import geopandas
import numpy
import shapely
from pmtiles.reader import MmapSource, Reader, all_tiles

from stonemark_tiles.common import boundaries, config, progress, regions

SCHEMA = 1
LAYERS = ("osm", "hillshade", "contours")
ATTRIBUTION = [
    "© OpenStreetMap contributors (ODbL)",
    "TINITALY/1.1, INGV (CC BY 4.0)",
]
ZONE_SIMPLIFY_DEGREES = 0.002
ZONE_DECIMALS = 4
VERSION_HASH_LENGTH = 8


def publish(area_name: str) -> Path:
    work_dir = config.BUILD_DIR / area_name
    publish_dir = work_dir / "publish"

    digests = {}
    for layer in LAYERS:
        progress.phase(f"catalogo: impronta di {layer}.pmtiles")
        digests[layer] = sha256(work_dir / f"{layer}.pmtiles")
    combined = hashlib.sha256("".join(digests[layer] for layer in LAYERS).encode()).hexdigest()
    version = f"{date.today().isoformat()}-{combined[:VERSION_HASH_LENGTH]}"

    version_dir = publish_dir / version
    version_dir.mkdir(parents=True, exist_ok=True)
    files = {}
    for layer in LAYERS:
        source = work_dir / f"{layer}.pmtiles"
        link = version_dir / source.name
        link.unlink(missing_ok=True)
        link.symlink_to(Path("..", "..", source.name))
        files[layer] = {
            "url": f"{version}/{source.name}",
            "size": source.stat().st_size,
            "sha256": digests[layer],
        }

    progress.phase("catalogo: zone")
    catalog = {
        "schema": SCHEMA,
        "version": version,
        "files": files,
        "zones": zones(work_dir),
        "attribution": ATTRIBUTION,
    }
    output = publish_dir / "catalog.json"
    output.write_text(json.dumps(catalog, ensure_ascii=False, separators=(",", ":")))
    return output


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as file:
        for block in iter(lambda: file.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def zones(work_dir: Path) -> list[dict]:
    shapes = geopandas.read_file(work_dir / "boundary.gpkg").to_crs("EPSG:4326")
    codes = boundaries.iso_codes(shapes)
    candidates = []
    for zone_id, values in regions.load().items():
        if not values.get("zone"):
            continue
        zone_codes = [values["iso"]] if isinstance(values["iso"], str) else values["iso"]
        parts = shapes[codes.isin(zone_codes)]
        if parts.empty:
            continue
        candidates.append((zone_id, values["name"], parts.geometry.union_all()))

    sizes = numpy.zeros(len(candidates), dtype=numpy.int64)
    for layer in LAYERS:
        sizes += zone_sizes(work_dir / f"{layer}.pmtiles", [shape for _, _, shape in candidates])

    return [
        {
            "id": zone_id,
            "name": name,
            "bounds": [round(value, ZONE_DECIMALS) for value in shape.bounds],
            "boundary": rounded_geojson(shape.simplify(ZONE_SIMPLIFY_DEGREES)),
            "download_size": int(size),
        }
        for (zone_id, name, shape), size in zip(candidates, sizes)
    ]


def zone_sizes(pmtiles_file: Path, shapes: list) -> numpy.ndarray:
    with pmtiles_file.open("rb") as file:
        reader = Reader(MmapSource(file))
        tiles = [(z, x, y, len(data)) for (z, x, y), data in all_tiles(reader.get_bytes)]
    z, x, y, size = (numpy.array(column) for column in zip(*tiles))
    west, south, east, north = tile_bounds(z, x, y)
    tree = shapely.STRtree(shapely.box(west, south, east, north))
    totals = numpy.zeros(len(shapes), dtype=numpy.int64)
    for index, shape in enumerate(shapes):
        totals[index] = size[tree.query(shape, predicate="intersects")].sum()
    return totals


def tile_bounds(z, x, y):
    n = 2.0**z
    west = x / n * 360 - 180
    east = (x + 1) / n * 360 - 180
    north = numpy.degrees(numpy.arctan(numpy.sinh(math.pi * (1 - 2 * y / n))))
    south = numpy.degrees(numpy.arctan(numpy.sinh(math.pi * (1 - 2 * (y + 1) / n))))
    return west, south, east, north


def rounded_geojson(shape) -> dict:
    rounded = shapely.set_precision(shape, 10**-ZONE_DECIMALS)
    return json.loads(shapely.to_geojson(rounded))
