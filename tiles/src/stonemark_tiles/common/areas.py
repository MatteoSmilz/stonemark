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
    if name not in areas:
        available = ", ".join(sorted(areas))
        raise SystemExit(f"Area sconosciuta: {name}. Aree disponibili: {available}")
    return areas[name]
