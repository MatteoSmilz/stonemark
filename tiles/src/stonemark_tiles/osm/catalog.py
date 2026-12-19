import hashlib
import json
import math
import os
import shutil
from datetime import date
from pathlib import Path

import numpy
import shapely
from pmtiles.reader import MmapSource, Reader, all_tiles
from shapely.ops import nearest_points, polylabel

from stonemark_tiles.common import config, progress, zones
from stonemark_tiles.terrain import contours, elevation, raster_tiles

SCHEMA = 1
LAYERS = ("osm", "hillshade", "contours", "elevation")
ATTRIBUTION = [
    "© OpenStreetMap contributors (ODbL)",
    "TINITALY/1.1, INGV (CC BY 4.0)",
]
VERSION_HASH_LENGTH = 8
ZONE_SIMPLIFY_DEGREES = 0.002
OVERVIEW_SIMPLIFY_DEGREES = 0.01
ZONE_DECIMALS = 4
HILLSHADE_MAX_ZOOM = 14
EXPECTED_ZOOMS = {
    "osm": (0, 14),
    "hillshade": (HILLSHADE_MAX_ZOOM - len(raster_tiles.OVERVIEW_FACTORS), HILLSHADE_MAX_ZOOM),
    "contours": (
        min(zooms[0] for zooms in contours.LAYER_ZOOMS.values()),
        max(zooms[1] for zooms in contours.LAYER_ZOOMS.values()),
    ),
    "elevation": (elevation.MIN_ZOOM, elevation.MAX_ZOOM),
}
KEEP_VERSIONS = 2
LABEL_TOLERANCE_DEGREES = 0.001
LABEL_INNER_FRACTION = 0.5


def publish(area_name: str) -> Path:
    work_dir = config.BUILD_DIR / area_name
    publish_dir = work_dir / "publish"
    search_paths = sorted((work_dir / "search").glob("*.sqlite"))
    national_path = work_dir / "search-national.idx"

    progress.phase("catalogo: controllo dei file")
    check_zooms(work_dir)

    digests = {}
    for layer in LAYERS:
        progress.phase(f"catalogo: impronta di {layer}.pmtiles")
        digests[f"{layer}.pmtiles"] = sha256(work_dir / f"{layer}.pmtiles")
    if search_paths:
        progress.phase("catalogo: impronta degli indici di ricerca")
    for path in search_paths:
        digests[f"search/{path.name}"] = sha256(path)
    if national_path.exists():
        progress.phase("catalogo: impronta dell'indice nazionale")
        digests[national_path.name] = sha256(national_path)
    combined = hashlib.sha256("".join(digests[key] for key in sorted(digests)).encode()).hexdigest()
    digest = combined[:VERSION_HASH_LENGTH]
    version = existing_version(publish_dir, digest) or f"{date.today().isoformat()}-{digest}"

    version_dir = publish_dir / version
    files = {}
    for layer in LAYERS:
        source = work_dir / f"{layer}.pmtiles"
        freeze(source, version_dir / source.name)
        files[layer] = {
            "url": f"{version}/{source.name}",
            "size": source.stat().st_size,
            "sha256": digests[source.name],
        }

    search_files = {}
    for path in search_paths:
        freeze(path, version_dir / "search" / path.name)
        search_files[path.stem] = {
            "url": f"{version}/search/{path.name}",
            "size": path.stat().st_size,
            "sha256": digests[f"search/{path.name}"],
        }

    national = None
    if national_path.exists():
        freeze(national_path, version_dir / national_path.name)
        national = {
            "url": f"{version}/{national_path.name}",
            "size": national_path.stat().st_size,
            "sha256": digests[national_path.name],
        }

    progress.phase("catalogo: zone")
    versions = published_versions(publish_dir, version)
    catalog = {
        "schema": SCHEMA,
        "version": version,
        "versions": versions,
        "files": files,
        **({"search_national": national} if national else {}),
        "zones": zone_entries(work_dir, search_files),
        "attribution": ATTRIBUTION,
    }
    output = publish_dir / "catalog.json"
    output.write_text(json.dumps(catalog, ensure_ascii=False, separators=(",", ":")))
    remove_old_versions(publish_dir, versions)
    return output


def freeze(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    target.unlink(missing_ok=True)
    try:
        os.link(source, target)
    except OSError:
        shutil.copy2(source, target)


def check_zooms(work_dir: Path) -> None:
    found = {}
    for layer in LAYERS:
        with (work_dir / f"{layer}.pmtiles").open("rb") as file:
            header = Reader(MmapSource(file)).header()
        found[layer] = (header["min_zoom"], header["max_zoom"])
    problems = zoom_problems(found)
    if problems:
        raise SystemExit("Pubblicazione fermata, file non completi:\n" + "\n".join(problems))


def zoom_problems(found: dict[str, tuple[int, int]]) -> list[str]:
    return [
        f"  {layer}.pmtiles: zoom {found[layer][0]}–{found[layer][1]}, attesi {expected[0]}–{expected[1]}"
        for layer, expected in EXPECTED_ZOOMS.items()
        if found[layer] != expected
    ]


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as file:
        for block in iter(lambda: file.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def zone_entries(work_dir: Path, search_files: dict[str, dict]) -> list[dict]:
    candidates = zones.load(work_dir)
    overview = zones.overview(work_dir)
    if overview is not None:
        candidates.append(overview)
    sizes = numpy.zeros(len(candidates), dtype=numpy.int64)
    for layer in LAYERS:
        sizes += zone_sizes(
            work_dir / f"{layer}.pmtiles", [(zone.shape, zone.max_zoom) for zone in candidates]
        )
    entries = []
    for zone, size in zip(candidates, sizes, strict=True):
        tolerance = OVERVIEW_SIMPLIFY_DEGREES if zone.kind == "overview" else ZONE_SIMPLIFY_DEGREES
        entry = {
            "id": zone.id,
            "name": zone.name,
            "kind": zone.kind,
            **({"parent": zone.parent} if zone.parent else {}),
            "bounds": [round(value, ZONE_DECIMALS) for value in zone.shape.bounds],
            "label": label_point(zone.shape),
            "boundary": rounded_geojson(zone.shape.simplify(tolerance)),
            "download_size": int(size),
        }
        if zone.max_zoom is not None:
            entry["max_zoom"] = zone.max_zoom
        if zone.id in search_files:
            entry["search"] = search_files[zone.id]
        entries.append(entry)
    return entries


def zone_sizes(pmtiles_file: Path, zones: list[tuple]) -> numpy.ndarray:
    totals = numpy.zeros(len(zones), dtype=numpy.int64)
    if not zones:
        return totals
    with pmtiles_file.open("rb") as file:
        reader = Reader(MmapSource(file))
        tiles = [(z, x, y, len(data)) for (z, x, y), data in all_tiles(reader.get_bytes)]
    z, x, y, size = (numpy.array(column) for column in zip(*tiles, strict=True))
    west, south, east, north = tile_bounds(z, x, y)
    tree = shapely.STRtree(shapely.box(west, south, east, north))
    for index, (shape, max_zoom) in enumerate(zones):
        hits = tree.query(shape, predicate="intersects")
        if max_zoom is not None:
            hits = hits[z[hits] <= max_zoom]
        totals[index] = size[hits].sum()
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


def published_versions(publish_dir: Path, current: str) -> list[str]:
    previous = sorted(
        (path for path in publish_dir.iterdir() if path.is_dir() and path.name != current),
        key=lambda path: path.stat().st_mtime,
        reverse=True,
    )
    return [current, *(path.name for path in previous)][:KEEP_VERSIONS]


def remove_old_versions(publish_dir: Path, keep: list[str]) -> None:
    for path in publish_dir.iterdir():
        if path.is_dir() and path.name not in keep:
            shutil.rmtree(path)
            progress.note(f"versione {path.name} tolta dalla pubblicazione")


def existing_version(publish_dir: Path, digest: str) -> str | None:
    if not publish_dir.exists():
        return None
    matches = sorted(
        path.name
        for path in publish_dir.iterdir()
        if path.is_dir() and path.name.endswith(f"-{digest}")
    )
    return matches[0] if matches else None


def label_point(shape) -> list[float]:
    largest = max(shape.geoms, key=lambda part: part.area) if hasattr(shape, "geoms") else shape
    pole = polylabel(largest, tolerance=LABEL_TOLERANCE_DEGREES)
    inner = largest.buffer(-largest.boundary.distance(pole) * LABEL_INNER_FRACTION)
    centroid = largest.centroid
    point = centroid if inner.contains(centroid) else nearest_points(inner, centroid)[0]
    return [round(point.x, ZONE_DECIMALS), round(point.y, ZONE_DECIMALS)]
