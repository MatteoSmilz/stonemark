import numpy as np

from stonemark_tiles.terrain.shading import ALPHA_LEVELS, FLAT_LEVEL, shadow_alpha, shadow_rgba


def alpha_of(value, valid=True):
    shade = np.array([[value]], dtype=np.uint8)
    return shadow_alpha(shade, np.array([[valid]]))[0, 0]


def test_flat_terrain_is_transparent():
    assert alpha_of(FLAT_LEVEL) == 0


def test_lit_slope_is_transparent():
    assert alpha_of(240) == 0


def test_full_shadow_is_opaque():
    assert alpha_of(0) >= 248


def test_shadow_grows_with_darkness():
    assert 0 < alpha_of(150) < alpha_of(90) < 255


def test_no_data_is_transparent():
    assert alpha_of(0, valid=False) == 0


def test_rgba_has_four_bands():
    shade = np.zeros((2, 3), dtype=np.uint8)
    rgba = shadow_rgba(shade, np.ones((2, 3), dtype=bool))
    assert rgba.shape == (4, 2, 3)


def test_alpha_uses_few_levels():
    shade = np.arange(256, dtype=np.uint8).reshape(16, 16)
    alpha = shadow_alpha(shade, np.ones((16, 16), dtype=bool))
    assert len(np.unique(alpha)) <= ALPHA_LEVELS
