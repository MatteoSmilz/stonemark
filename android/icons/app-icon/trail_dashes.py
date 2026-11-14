#!/usr/bin/env python3
"""Genera il pathData tratteggiato del sentiero nello sfondo dell'icona dell'app.

I Vector Drawable di Android non supportano il tratteggio delle linee: questo script
campiona la curva del sentiero e la spezza in trattini, ognuno scritto come "M ... L ...".

Uso:
    python3 trail_dashes.py
e copia l'output nell'attributo pathData del sentiero in
app/src/main/res/drawable/ic_launcher_background.xml
"""

import math

Point = tuple[float, float]
Curve = tuple[Point, Point, Point, Point]

TRAIL: list[Curve] = [
    ((20, 88), (28, 82), (30, 74), (26, 66)),
    ((26, 66), (22, 58), (28, 50), (36, 44)),
    ((36, 44), (42, 40), (40, 34), (42, 30)),
]
DASH = 2.4
GAP = 2.0
SAMPLES_PER_CURVE = 400


def bezier(p0: Point, p1: Point, p2: Point, p3: Point, t: float) -> Point:
    u = 1 - t
    x = u**3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t**3 * p3[0]
    y = u**3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t**3 * p3[1]
    return (x, y)


def sample(curves: list[Curve]) -> list[Point]:
    points: list[Point] = []
    for curve in curves:
        points += [
            bezier(*curve, i / SAMPLES_PER_CURVE) for i in range(SAMPLES_PER_CURVE)
        ]
    points.append(curves[-1][3])
    return points


def split_into_dashes(
    points: list[Point], dash: float, gap: float
) -> list[list[Point]]:
    """Percorre la linea alternando tratti disegnati (dash) e pause (gap)."""
    dashes: list[list[Point]] = []
    current = [points[0]]
    drawing = True
    remaining = dash
    for a, b in zip(points, points[1:]):
        segment = math.dist(a, b)
        while segment >= remaining:
            t = remaining / segment
            cut = (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)
            if drawing:
                current.append(cut)
                dashes.append(current)
            else:
                current = [cut]
            segment -= remaining
            a = cut
            drawing = not drawing
            remaining = dash if drawing else gap
        remaining -= segment
        if drawing:
            current.append(b)
    if drawing and len(current) > 1:
        dashes.append(current)
    return dashes


def thin(dash: list[Point]) -> list[Point]:
    if len(dash) <= 4:
        return dash
    n = len(dash)
    return [dash[0], dash[n // 3], dash[2 * n // 3], dash[-1]]


def to_path_data(dashes: list[list[Point]]) -> str:
    """Scrive i trattini nel formato pathData di Android."""
    parts = []
    for dash in dashes:
        coords = " L".join(f"{x:.2f},{y:.2f}" for x, y in thin(dash))
        parts.append(f"M{coords}")
    return " ".join(parts)


def main() -> None:
    print(to_path_data(split_into_dashes(sample(TRAIL), DASH, GAP)))


if __name__ == "__main__":
    main()
