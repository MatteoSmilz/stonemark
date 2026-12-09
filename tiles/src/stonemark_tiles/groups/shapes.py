import logging
import statistics
from collections import defaultdict
from dataclasses import dataclass

import numpy as np
import shapely
from pyproj import Transformer
from shapely.geometry import MultiPoint, Point
from shapely.geometry.base import BaseGeometry
from shapely.ops import unary_union

from stonemark_tiles.groups.wikidata import Peak

log = logging.getLogger(__name__)

REACH_METERS = 5_000
OUTLIER_METERS = 25_000
SIMPLIFY_METERS = 50
GAP_METERS = 4_000
ISLAND_SHARE = 0.15
BRIDGE_METERS = 5_000
BRIDGE_WARNING_METERS = 10_000

_TO_METERS = Transformer.from_crs("EPSG:4326", "EPSG:3035", always_xy=True)
_TO_DEGREES = Transformer.from_crs("EPSG:3035", "EPSG:4326", always_xy=True)


def to_meters(geometry: BaseGeometry) -> BaseGeometry:
    return shapely.transform(
        geometry, lambda xy: np.column_stack(_TO_METERS.transform(xy[:, 0], xy[:, 1]))
    )


def to_degrees(geometry: BaseGeometry) -> BaseGeometry:
    return shapely.transform(
        geometry, lambda xy: np.column_stack(_TO_DEGREES.transform(xy[:, 0], xy[:, 1]))
    )


@dataclass(frozen=True)
class Group:
    id: str
    name: str
    parent: str | None


class GroupError(ValueError):
    """L'elenco o i dati non permettono di costruire le aree: cosa correggere è scritto nel messaggio."""


def areas(
    groups: list[Group], peaks: dict[str, list[Peak]], limit: BaseGeometry
) -> dict[str, BaseGeometry]:
    depth = _depths(groups)
    owner = _owners(groups, peaks)
    own = _without_outliers(owner)
    limit_m = to_meters(limit)

    points = [(group, point) for group, group_points in own.items() for point in group_points]
    cells = shapely.voronoi_polygons(
        MultiPoint([point for _, point in points]),
        extend_to=limit_m.envelope,
        ordered=True,
    )
    pieces: dict[str, list[BaseGeometry]] = defaultdict(list)
    for (group, _), cell in zip(points, cells.geoms, strict=True):
        pieces[group].append(cell)

    owned = sorted(pieces)
    raw = [
        unary_union(pieces[group])
        .intersection(unary_union([point.buffer(REACH_METERS) for point in own[group]]))
        .intersection(limit_m)
        for group in owned
    ]
    raw = _consolidate(dict(zip(owned, raw, strict=True)), limit_m)
    shapes = dict(
        zip(
            owned,
            shapely.coverage_simplify([raw[group] for group in owned], SIMPLIFY_METERS),
            strict=True,
        )
    )

    for group in sorted(groups, key=lambda it: -depth[it.id]):
        children = [
            shapes[child.id] for child in groups if child.parent == group.id and child.id in shapes
        ]
        if children:
            shapes[group.id] = unary_union([*children, shapes.get(group.id, shapely.Polygon())])

    result = {}
    for group in groups:
        shape = shapes.get(group.id)
        if shape is None or shape.is_empty:
            raise GroupError(f"{group.id}: nessuna cima utilizzabile")
        bridged = _bridged(group.id, _polygonal(shape))
        result[group.id] = _polygonal(to_degrees(bridged))
    return result


def _depths(groups: list[Group]) -> dict[str, int]:
    by_id = {group.id: group for group in groups}
    depths = {}
    for group in groups:
        depth, current, seen = 0, group, {group.id}
        while current.parent is not None:
            if current.parent not in by_id:
                raise GroupError(f"{current.id}: il genitore {current.parent} non è nell'elenco")
            current = by_id[current.parent]
            if current.id in seen:
                raise GroupError(f"{group.id}: i genitori fanno un giro")
            seen.add(current.id)
            depth += 1
        depths[group.id] = depth
    return depths


def _owners(
    groups: list[Group], peaks: dict[str, list[Peak]]
) -> dict[str, dict[str, tuple[Point, str | None]]]:
    by_id = {group.id: group for group in groups}
    centers = {
        group: _median([_TO_METERS.transform(peak.lon, peak.lat) for peak in group_peaks])
        for group, group_peaks in peaks.items()
        if group_peaks
    }
    places: dict[str, tuple[Point, str | None]] = {}
    candidates: dict[str, set[str]] = defaultdict(set)
    seen: dict[tuple[int, int], str] = {}
    for group, group_peaks in peaks.items():
        for peak in group_peaks:
            x, y = _TO_METERS.transform(peak.lon, peak.lat)
            if seen.setdefault((round(x), round(y)), peak.id) != peak.id:
                continue
            places[peak.id] = (Point(x, y), peak.name)
            candidates[peak.id].add(group)

    result: dict[str, dict[str, tuple[Point, str | None]]] = defaultdict(dict)
    for peak_id, owners in candidates.items():
        deepest = [
            group
            for group in owners
            if not any(other != group and _contains(by_id, other, group) for other in owners)
        ]
        point, name = places[peak_id]
        owner = min(deepest, key=lambda group: point.distance(centers[group]))
        if len(deepest) > 1:
            log.warning(
                "cima %s (%s) in %s: va a %s, il più vicino",
                name or "senza nome",
                peak_id,
                ", ".join(sorted(deepest)),
                owner,
            )
        result[owner][peak_id] = places[peak_id]
    return result


def _median(points: list[tuple[float, float]]) -> Point:
    return Point(statistics.median(x for x, _ in points), statistics.median(y for _, y in points))


def _contains(by_id: dict[str, Group], inner: str, outer: str) -> bool:
    current: str | None = inner
    while current is not None:
        if current == outer:
            return True
        current = by_id[current].parent
    return False


def _without_outliers(
    owner: dict[str, dict[str, tuple[Point, str | None]]],
) -> dict[str, list[Point]]:
    result = {}
    for group, places in owner.items():
        points = [point for point, _ in places.values()]
        center = Point(
            statistics.median(point.x for point in points),
            statistics.median(point.y for point in points),
        )
        kept = []
        for peak_id, (point, name) in places.items():
            distance = point.distance(center)
            if distance > OUTLIER_METERS:
                log.warning(
                    "%s: cima %s (%s) scartata, a %.0f km dalle altre",
                    group,
                    name or "senza nome",
                    peak_id,
                    distance / 1000,
                )
            else:
                kept.append(point)
        result[group] = kept
    return result


def _consolidate(shapes: dict[str, BaseGeometry], limit: BaseGeometry) -> dict[str, BaseGeometry]:
    return _move_islands(_close_gaps(shapes, limit))


def _close_gaps(shapes: dict[str, BaseGeometry], limit: BaseGeometry) -> dict[str, BaseGeometry]:
    result = dict(shapes)
    for group in sorted(shapes):
        shape = result[group]
        if len(_parts(shape)) < 2:
            continue
        closed = shape.buffer(GAP_METERS / 2).buffer(-GAP_METERS / 2).intersection(limit)
        taken = unary_union([other for name, other in result.items() if name != group])
        result[group] = unary_union([shape, closed.difference(taken)])
    return result


def _move_islands(shapes: dict[str, BaseGeometry]) -> dict[str, BaseGeometry]:
    result = dict(shapes)
    for group in sorted(shapes):
        parts = _parts(result[group])
        if len(parts) < 2:
            continue
        total = sum(part.area for part in parts)
        kept = []
        for part in parts:
            if part.area >= ISLAND_SHARE * total:
                kept.append(part)
                continue
            borders = {
                name: part.boundary.intersection(other.buffer(1)).length
                for name, other in result.items()
                if name != group
            }
            neighbour = max(borders, key=borders.get, default=None)
            if neighbour is not None and borders[neighbour] > 0:
                result[neighbour] = unary_union([result[neighbour], part])
                log.info("%s: un'isola di %.1f km² va a %s", group, part.area / 1e6, neighbour)
        result[group] = unary_union(kept)
    return result


def _parts(shape: BaseGeometry) -> list[BaseGeometry]:
    shape = _polygonal(shape)
    if shape.is_empty:
        return []
    return list(shape.geoms) if hasattr(shape, "geoms") else [shape]


def _bridged(group: str, shape: BaseGeometry) -> BaseGeometry:
    parts = sorted(_parts(shape), key=lambda part: -part.area)
    if len(parts) < 2:
        return shape
    joined, rest = parts[0], parts[1:]
    while rest:
        nearest = min(rest, key=joined.distance)
        line = shapely.shortest_line(joined, nearest)
        start, end = line.coords
        bridge = (
            shapely.LineString([start, end]).buffer(BRIDGE_METERS / 2)
            if line.length > 0
            else Point(start).buffer(BRIDGE_METERS / 2)
        )
        joined = unary_union([joined, nearest, bridge])
        rest.remove(nearest)
        level = logging.WARNING if line.length > BRIDGE_WARNING_METERS else logging.INFO
        log.log(level, "%s: ponte di %.1f km", group, line.length / 1000)
    return joined


def _polygonal(shape: BaseGeometry) -> BaseGeometry:
    shape = shapely.make_valid(shape)
    polygons = [
        part for part in shapely.get_parts(shape) if part.geom_type in ("Polygon", "MultiPolygon")
    ]
    return unary_union(polygons) if polygons else shapely.Polygon()
