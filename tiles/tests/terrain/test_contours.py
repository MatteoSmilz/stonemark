import itertools
import json

from stonemark_tiles.terrain.contours import LAYER_ZOOMS, layer_config


def test_zoom_ranges_are_contiguous():
    ranges = sorted(LAYER_ZOOMS.values())
    for (_, previous_max), (next_min, _) in itertools.pairwise(ranges):
        assert next_min == previous_max + 1


def test_layer_config_is_valid_json():
    conf = json.loads(layer_config())
    assert conf["contour"] == {"minzoom": 13, "maxzoom": 13}
    assert set(conf) == set(LAYER_ZOOMS)
