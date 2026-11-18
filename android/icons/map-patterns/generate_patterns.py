#!/usr/bin/env python3
import math
import random
from pathlib import Path

TILE = 32
OUTPUT_DIR = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "res" / "drawable"

SCREE_SEED = 21
SCREE_DOTS = 36
SCREE_RADIUS = (0.35, 0.7)
SCREE_COLOR = "#8D8478"
SCREE_ALPHA = 0.8

ROCK_SEED = 5
ROCK_STROKES = 56
ROCK_LENGTH = (2.0, 4.5)
ROCK_COLOR = "#6F665B"
ROCK_ALPHA = 0.75
ROCK_WIDTH = 0.7

QUARRY_SPACING = 8
QUARRY_COLOR = "#9A9286"
QUARRY_WIDTH = 0.8

OFFSETS = [(dx, dy) for dx in (-TILE, 0, TILE) for dy in (-TILE, 0, TILE)]


def overlaps_tile(x: float, y: float, margin: float) -> bool:
    return -margin <= x <= TILE + margin and -margin <= y <= TILE + margin


def circle(x: float, y: float, r: float) -> str:
    return f"M{x - r:.2f},{y:.2f} a{r:.2f},{r:.2f} 0 1,0 {2 * r:.2f},0 a{r:.2f},{r:.2f} 0 1,0 {-2 * r:.2f},0 "


def scree_path() -> str:
    rnd = random.Random(SCREE_SEED)
    dots = [(rnd.uniform(0, TILE), rnd.uniform(0, TILE), rnd.uniform(*SCREE_RADIUS)) for _ in range(SCREE_DOTS)]
    return "".join(
        circle(x + dx, y + dy, r)
        for x, y, r in dots
        for dx, dy in OFFSETS
        if overlaps_tile(x + dx, y + dy, r)
    )


def rock_path() -> str:
    rnd = random.Random(ROCK_SEED)
    parts = []
    for _ in range(ROCK_STROKES):
        x, y = rnd.uniform(0, TILE), rnd.uniform(0, TILE)
        length = rnd.uniform(*ROCK_LENGTH)
        angle = math.radians(rnd.choice([rnd.uniform(25, 70), rnd.uniform(25, 70), rnd.uniform(-60, -20)]))
        hx, hy = length * math.cos(angle) / 2, length * math.sin(angle) / 2
        for dx, dy in OFFSETS:
            cx, cy = x + dx, y + dy
            if overlaps_tile(cx, cy, length):
                parts.append(f"M{cx - hx:.2f},{cy - hy:.2f} L{cx + hx:.2f},{cy + hy:.2f} ")
    return "".join(parts)


def quarry_path() -> str:
    """Righe diagonali y = x + c, abbastanza lunghe da attraversare tutta la piastrella."""
    return "".join(
        f"M-1,{c - 1} L{TILE + 1},{c + TILE + 1} "
        for c in range(-TILE, TILE + 1, QUARRY_SPACING)
    )


def vector(path_attributes: str) -> str:
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Generato da android/icons/map-patterns/generate_patterns.py: non modificare a mano. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{TILE}dp"
    android:height="{TILE}dp"
    android:viewportWidth="{TILE}"
    android:viewportHeight="{TILE}">
    <path
{path_attributes} />
</vector>
"""


def main() -> None:
    scree = vector(
        f'        android:fillColor="{SCREE_COLOR}"\n'
        f'        android:fillAlpha="{SCREE_ALPHA}"\n'
        f'        android:pathData="{scree_path().strip()}"'
    )
    rock = vector(
        f'        android:strokeColor="{ROCK_COLOR}"\n'
        f'        android:strokeAlpha="{ROCK_ALPHA}"\n'
        f'        android:strokeWidth="{ROCK_WIDTH}"\n'
        f'        android:strokeLineCap="round"\n'
        f'        android:pathData="{rock_path().strip()}"'
    )
    quarry = vector(
        f'        android:strokeColor="{QUARRY_COLOR}"\n'
        f'        android:strokeWidth="{QUARRY_WIDTH}"\n'
        f'        android:pathData="{quarry_path().strip()}"'
    )
    (OUTPUT_DIR / "pattern_quarry.xml").write_text(quarry)
    (OUTPUT_DIR / "pattern_scree.xml").write_text(scree)
    (OUTPUT_DIR / "pattern_rock.xml").write_text(rock)
    print(f"Scritti pattern_scree.xml, pattern_rock.xml e pattern_quarry.xml in {OUTPUT_DIR}")


if __name__ == "__main__":
    main()