import tomllib
from dataclasses import dataclass

from stonemark_tiles.common import config
from stonemark_tiles.common.bounds import Bounds

AREAS_FILE = config.TILES_DIR / "areas.toml"

OSM_REGIONS = {"nord-ovest", "nord-est", "centro", "sud", "isole"}


@dataclass(frozen=True)
class Area:
    name: str
    bounds: Bounds
    osm: str
    description: str = ""


def load() -> dict[str, Area]:
    with AREAS_FILE.open("rb") as file:
        data = tomllib.load(file)
    return {
        name: Area(
            name=name,
            bounds=Bounds(*values["bounds"]),
            osm=values["osm"],
            description=values.get("description", ""),
        )
        for name, values in data.items()
    }


def get(name: str) -> Area:
    areas = load()
    if name in areas:
        return areas[name]
    from stonemark_tiles.common import regions

    if name in regions.load():
        return regions.get(name)
    available = ", ".join(sorted(areas) + sorted(regions.load()))
    raise SystemExit(f"Area o regione sconosciuta: {name}. Disponibili: {available}")
