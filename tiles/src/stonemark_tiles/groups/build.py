import json
import logging
import tomllib
from pathlib import Path

from shapely.geometry import Point, mapping
from shapely.geometry.base import BaseGeometry

from stonemark_tiles.groups import wikidata
from stonemark_tiles.groups.shapes import Group, areas

GROUPS_FILE = Path(__file__).resolve().parents[3] / "groups.toml"

log = logging.getLogger(__name__)


def load_list() -> tuple[list[Group], dict[str, str]]:
    entries = tomllib.loads(GROUPS_FILE.read_text())
    groups = [
        Group(group_id, values["name"], values.get("parent"))
        for group_id, values in entries.items()
    ]
    return groups, {group_id: values["wikidata"] for group_id, values in entries.items()}


def build(work_dir: Path, limit: BaseGeometry) -> list[tuple[Group, BaseGeometry]]:
    groups, chains = load_list()
    cache = work_dir / "groups" / "peaks"
    peaks = {
        group.id: [
            peak
            for peak in wikidata.cached(chains[group.id], cache)
            if limit.contains(Point(peak.lon, peak.lat))
        ]
        for group in groups
    }
    present = _with_peaks(groups, peaks)
    if not present:
        return []
    shapes = areas(present, {group.id: peaks[group.id] for group in present}, limit)

    features = [
        {
            "type": "Feature",
            "geometry": mapping(shapes[group.id]),
            "properties": {"id": group.id, "name": group.name, "parent": group.parent},
        }
        for group in present
    ]
    (work_dir / "groups.geojson").write_text(
        json.dumps({"type": "FeatureCollection", "features": features}, ensure_ascii=False)
    )
    log.info("gruppi montuosi: %d (%s)", len(present), ", ".join(group.id for group in present))
    return [(group, shapes[group.id]) for group in present]


def _with_peaks(groups: list[Group], peaks: dict[str, list]) -> list[Group]:
    present = {group.id for group in groups if peaks[group.id]}
    changed = True
    while changed:
        changed = False
        for group in groups:
            if group.id in present and group.parent and group.parent not in present:
                present.add(group.parent)
                changed = True
    return [
        Group(group.id, group.name, group.parent if group.parent in present else None)
        for group in groups
        if group.id in present
    ]
