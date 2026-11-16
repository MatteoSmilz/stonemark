from shapely.geometry import LineString

from stonemark_tiles.terrain.smoothing import chaikin, smooth

CORNER = [(0.0, 0.0), (10.0, 0.0), (10.0, 10.0)]
SQUARE = [(0.0, 0.0), (10.0, 0.0), (10.0, 10.0), (0.0, 10.0), (0.0, 0.0)]


def test_open_line_keeps_endpoints():
    result = chaikin(CORNER, iterations=2)
    assert result[0] == CORNER[0]
    assert result[-1] == CORNER[-1]


def test_corner_is_cut():
    result = chaikin(CORNER, iterations=1)
    assert (10.0, 0.0) not in result


def test_closed_line_stays_closed():
    result = chaikin(SQUARE, iterations=2)
    assert result[0] == result[-1]


def test_short_line_is_unchanged():
    line = [(0.0, 0.0), (1.0, 1.0)]
    assert chaikin(line, iterations=3) == line


def test_smooth_removes_points_on_straight_parts():
    straight = LineString([(0, 0), (5, 0), (10, 0), (15, 0), (20, 0)])
    result = smooth(straight, iterations=2, tolerance=1)
    assert len(result.coords) == 2
