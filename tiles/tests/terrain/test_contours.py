import itertools
import json

import geopandas
from shapely.geometry import LineString

from stonemark_tiles.terrain.contours import LAYER_ZOOMS, drop_small_rings, layer_config


def test_zoom_ranges_are_contiguous():
    ranges = sorted(LAYER_ZOOMS.values())
    for (_, previous_max), (next_min, _) in itertools.pairwise(ranges):
        assert next_min == previous_max + 1


def test_layer_config_is_valid_json():
    conf = json.loads(layer_config())
    assert conf["contour"] == {"minzoom": 13, "maxzoom": 13}
    assert set(conf) == set(LAYER_ZOOMS)


def test_small_closed_contours_are_dropped():
    small_ring = LineString([(0, 0), (30, 0), (30, 30), (0, 30), (0, 0)])
    big_ring = LineString([(0, 0), (300, 0), (300, 300), (0, 300), (0, 0)])
    short_open = LineString([(0, 0), (50, 0)])
    lines = geopandas.GeoDataFrame(geometry=[small_ring, big_ring, short_open], crs="EPSG:32632")

    kept = drop_small_rings(lines, 200)

    assert len(kept) == 2
    assert not kept.geometry.iloc[0].equals(small_ring)
