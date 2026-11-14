import itertools

from shapely.geometry import LineString, MultiLineString
from shapely.geometry.base import BaseGeometry

Coords = list[tuple[float, float]]


def chaikin(coords: Coords, iterations: int) -> Coords:
    closed = len(coords) > 2 and coords[0] == coords[-1]
    for _ in range(iterations):
        if len(coords) < 3:
            return coords
        result: Coords = [] if closed else [coords[0]]
        for (x0, y0), (x1, y1) in itertools.pairwise(coords):
            result.append((0.75 * x0 + 0.25 * x1, 0.75 * y0 + 0.25 * y1))
            result.append((0.25 * x0 + 0.75 * x1, 0.25 * y0 + 0.75 * y1))
        result.append(result[0] if closed else coords[-1])
        coords = result
    return coords


def smooth(geometry: BaseGeometry, iterations: int, tolerance: float) -> BaseGeometry:
    if isinstance(geometry, MultiLineString):
        parts = [smooth(part, iterations, tolerance) for part in geometry.geoms]
        return MultiLineString(parts)
    if isinstance(geometry, LineString):
        smoothed = LineString(chaikin(list(geometry.coords), iterations))
        return smoothed.simplify(tolerance, preserve_topology=False)
    return geometry
