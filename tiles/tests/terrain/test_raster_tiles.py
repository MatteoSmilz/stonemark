import io

import numpy as np
from PIL import Image

from stonemark_tiles.terrain import shading
from stonemark_tiles.terrain.raster_tiles import requantize


def test_requantized_tile_has_only_the_shadow_levels():
    rng = np.random.default_rng(0)
    pixels = np.zeros((256, 256, 4), dtype=np.uint8)
    pixels[..., :3] = shading.SHADOW_COLOR
    pixels[..., 3] = rng.integers(0, 256, size=(256, 256), dtype=np.uint8)
    buffer = io.BytesIO()
    Image.fromarray(pixels, "RGBA").save(buffer, "WEBP", lossless=True)

    result = np.array(Image.open(io.BytesIO(requantize(buffer.getvalue(), shading.quantize))))

    step = 256 // shading.ALPHA_LEVELS
    assert set(np.unique(result[..., 3]) % step) == {0}
    assert len(np.unique(result[..., 3])) <= shading.ALPHA_LEVELS
