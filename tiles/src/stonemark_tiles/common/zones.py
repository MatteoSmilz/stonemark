from dataclasses import dataclass
from pathlib import Path

import geopandas
from shapely.geometry.base import BaseGeometry

from stonemark_tiles.common import boundaries, regions


@dataclass(frozen=True)
class Zone:
    id: str
    name: str
    shape: BaseGeometry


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
    return zones
