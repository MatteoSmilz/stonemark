from pathlib import Path

import geopandas

from stonemark_tiles.common import config, progress, zones
from stonemark_tiles.search import database, names

METRIC_CRS = "EPSG:32632"
ZONE_MARGIN_M = 1000


def build(name: str) -> list[Path]:
    work_dir = config.BUILD_DIR / name
    area_zones = zones.load(work_dir)
    if not area_zones:
        progress.note("ricerca: nessuna zona per quest'area, nessun indice")
        return []
    features = names.select(names.load(work_dir / "search-names.tsv"))
    assigned = assign(features, area_zones)
    outputs = []
    for zone in area_zones:
        rows = assigned[assigned["zone_id"] == zone.id]
        outputs.append(database.write(rows, zone.id, work_dir / "search" / f"{zone.id}.sqlite"))
        progress.note(f"ricerca: {zone.name}, {len(rows)} elementi")
    return outputs


def assign(features, area_zones: list[zones.Zone]):
    points = geopandas.GeoDataFrame(
        features,
        geometry=geopandas.points_from_xy(features["lon"], features["lat"]),
        crs="EPSG:4326",
    )
    shapes = geopandas.GeoDataFrame(
        {"zone_id": [zone.id for zone in area_zones]},
        geometry=[zone.shape for zone in area_zones],
        crs="EPSG:4326",
    )
    shapes = shapes.to_crs(METRIC_CRS)
    shapes["geometry"] = shapes.buffer(ZONE_MARGIN_M)
    joined = geopandas.sjoin(points.to_crs(METRIC_CRS), shapes, predicate="within", how="inner")
    return joined.drop(columns=["geometry", "index_right"]).drop_duplicates(
        subset=["zone_id", "osm_type", "osm_id"]
    )
