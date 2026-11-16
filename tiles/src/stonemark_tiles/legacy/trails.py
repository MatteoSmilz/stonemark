from pathlib import Path

from stonemark_tiles.common import config, gdal
from stonemark_tiles.common.bounds import Bounds

LAYER = "trail"
MIN_ZOOM = 11
MAX_ZOOM = 14

QUERY = f"""
SELECT
    geom,
    name,
    hstore_get_value(other_tags, 'ref') AS ref,
    hstore_get_value(other_tags, 'sac_scale') AS sac_scale,
    hstore_get_value(other_tags, 'cai_scale') AS cai_scale
FROM {LAYER}_raw
"""


def extract_raw(osm_file: Path, bounds: Bounds, output: Path) -> Path:
    """Prima fase: dall'OSM solo la tabella delle linee, filtrata ai sentieri del riquadro.

    Chiedendo una sola tabella per nome, GDAL non accumula in memoria le altre.
    """
    output.unlink(missing_ok=True)
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "GPKG",
            "-spat",
            str(bounds.west),
            str(bounds.south),
            str(bounds.east),
            str(bounds.north),
            "-where",
            "highway = 'path'",
            "-nln",
            f"{LAYER}_raw",
            str(output),
            str(osm_file),
            "lines",
        ]
    )
    return output


def select_fields(raw: Path, output: Path) -> Path:
    """Seconda fase: tiene nome, numero e difficoltà, ognuno nel suo campo."""
    output.unlink(missing_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "GPKG",
            "-dialect",
            "SQLite",
            "-sql",
            QUERY,
            "-nln",
            LAYER,
            str(output),
            str(raw),
        ]
    )
    return output


def to_pmtiles(source: Path, output: Path) -> Path:
    output.unlink(missing_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "PMTiles",
            "-dsco",
            f"MINZOOM={MIN_ZOOM}",
            "-dsco",
            f"MAXZOOM={MAX_ZOOM}",
            str(output),
            str(source),
        ],
    )
    return output


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    """Dall'estratto OSM a build/<name>/trails.pmtiles."""
    work_dir = config.BUILD_DIR / name
    raw = extract_raw(osm_file, bounds, work_dir / "trails-raw.gpkg")
    trails = select_fields(raw, work_dir / "trails.gpkg")
    return to_pmtiles(trails, work_dir / "trails.pmtiles")
