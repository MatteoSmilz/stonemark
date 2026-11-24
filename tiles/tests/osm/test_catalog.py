import numpy
from shapely.geometry import box

from stonemark_tiles.osm.catalog import tile_bounds


def test_bounds_of_the_whole_world_tile():
    west, south, east, north = tile_bounds(numpy.array([0]), numpy.array([0]), numpy.array([0]))
    assert west[0] == -180 and east[0] == 180
    assert round(north[0], 4) == 85.0511 and round(south[0], 4) == -85.0511


def test_a_tile_in_the_alps_contains_aosta():
    x, y = 532, 365
    west, south, east, north = tile_bounds(numpy.array([10]), numpy.array([x]), numpy.array([y]))
    assert box(west[0], south[0], east[0], north[0]).contains(box(7.32, 45.74, 7.321, 45.741))
