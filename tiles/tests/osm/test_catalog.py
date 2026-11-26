import numpy
from shapely.geometry import box

from stonemark_tiles.osm.catalog import EXPECTED_ZOOMS, tile_bounds, zoom_problems


def test_bounds_of_the_whole_world_tile():
    west, south, east, north = tile_bounds(numpy.array([0]), numpy.array([0]), numpy.array([0]))
    assert west[0] == -180 and east[0] == 180
    assert round(north[0], 4) == 85.0511 and round(south[0], 4) == -85.0511


def test_a_tile_in_the_alps_contains_aosta():
    x, y = 532, 365
    west, south, east, north = tile_bounds(numpy.array([10]), numpy.array([x]), numpy.array([y]))
    assert box(west[0], south[0], east[0], north[0]).contains(box(7.32, 45.74, 7.321, 45.741))


def test_complete_files_pass_and_a_hillshade_with_only_zoom_14_is_stopped():
    assert zoom_problems(dict(EXPECTED_ZOOMS)) == []
    broken = {**EXPECTED_ZOOMS, "hillshade": (14, 14)}
    problems = zoom_problems(broken)
    assert len(problems) == 1 and "hillshade" in problems[0]


def test_expected_zooms_follow_the_pipeline():
    assert EXPECTED_ZOOMS["hillshade"] == (8, 14)
    assert EXPECTED_ZOOMS["contours"] == (11, 13)
