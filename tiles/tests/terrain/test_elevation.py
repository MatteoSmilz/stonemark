from types import SimpleNamespace

import numpy as np

from stonemark_tiles.terrain.elevation import decode, encode, tile_range


def test_heights_survive_the_colors_to_a_decimeter():
    heights = np.array([[0.0, 4807.9, -3.5, 1234.56, 9.04]])
    valid = np.ones_like(heights, dtype=bool)
    assert np.allclose(decode(encode(heights, valid)), heights, atol=0.051)


def test_missing_data_is_black():
    rgb = encode(np.array([[1000.0, 2000.0]]), np.array([[False, True]]))
    assert (rgb[0, 0] == 0).all()
    assert (rgb[0, 1] != 0).any()


def test_the_whole_world_at_zoom_one_is_four_tiles():
    world = SimpleNamespace(west=-180, south=-85, east=180, north=85)
    assert tile_range(world, 1) == (0, 0, 1, 1)


def test_aosta_at_zoom_thirteen():
    point = SimpleNamespace(west=7.32, south=45.74, east=7.32, north=45.74)
    assert tile_range(point, 13) == (4262, 2922, 4262, 2922)
