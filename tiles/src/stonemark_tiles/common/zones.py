from dataclasses import dataclass
from pathlib import Path

import geopandas
from shapely.geometry.base import BaseGeometry

from stonemark_tiles.common import boundaries, regions
from stonemark_tiles.groups import build as groups

OVERVIEW_ID = "overview"
OVERVIEW_MAX_ZOOM = 9


@dataclass(frozen=True)
class Zone:
    id: str
    name: str
    shape: BaseGeometry
    kind: str = "region"
    max_zoom: int | None = None
    parent: str | None = None


def load(work_dir: Path) -> list[Zone]:
    boundary = work_dir / "boundary.gpkg"
    if not boundary.exists():
        return []
    shapes = geopandas.read_file(boundary).to_crs("EPSG:4326")
    codes = boundaries.iso_codes(shapes)
    zones = []
    for zone_id, values in regions.load().items():
        if not values.get("zone"):
            continue
        zone_codes = [values["iso"]] if isinstance(values["iso"], str) else values["iso"]
        parts = shapes[codes.isin(zone_codes)]
        if not parts.empty:
            zones.append(Zone(zone_id, values["name"], parts.geometry.union_all()))
    area = shapes.geometry.union_all()
    for group, shape in groups.build(work_dir, area):
        zones.append(Zone(group.id, group.name, shape, kind="group", parent=group.parent))
    return zones


def overview(work_dir: Path) -> Zone | None:
    boundary = work_dir / "boundary.gpkg"
    if not boundary.exists():
        return None
    shape = geopandas.read_file(boundary).to_crs("EPSG:4326").geometry.union_all()
    name = regions.load().get(work_dir.name, {}).get("name", work_dir.name)
    return Zone(OVERVIEW_ID, name, shape, kind="overview", max_zoom=OVERVIEW_MAX_ZOOM)
