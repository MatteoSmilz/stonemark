import numpy as np

ALPHA_LEVELS = 32
FLAT_LEVEL = 180
SHADOW_COLOR = (45, 38, 30)


def quantize(alpha: np.ndarray) -> np.ndarray:
    """Arrotonda la trasparenza ad ALPHA_LEVELS livelli: pochi valori diversi, tasselli più leggeri."""
    step = 256 / ALPHA_LEVELS
    return (np.floor(alpha.astype(np.float32) / step) * step).astype(np.uint8)


def shadow_alpha(shade: np.ndarray, valid: np.ndarray, flat_level: int = FLAT_LEVEL) -> np.ndarray:
    darkness = (flat_level - shade.astype(np.float32)) / flat_level
    alpha = quantize(np.clip(darkness * 255, 0, 255))
    alpha[~valid] = 0
    return alpha


def shadow_rgba(shade: np.ndarray, valid: np.ndarray) -> np.ndarray:
    height, width = shade.shape
    rgba = np.empty((4, height, width), dtype=np.uint8)
    for band, value in enumerate(SHADOW_COLOR):
        rgba[band] = value
    rgba[3] = shadow_alpha(shade, valid)
    return rgba
