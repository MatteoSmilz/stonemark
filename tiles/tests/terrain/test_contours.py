import itertools
import json
from pathlib import Path

import geopandas
from shapely.geometry import LineString

from stonemark_tiles.terrain import contours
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


def test_refine_in_chunks_keeps_every_line(tmp_path, monkeypatch):
    lines = geopandas.GeoDataFrame(
        {"ele": [100, 120, 140, 160, 180]},
        geometry=[LineString([(0, y), (500, y + 10), (1000, y)]) for y in range(0, 500, 100)],
        crs="EPSG:32632",
    )
    source = tmp_path / "lines.gpkg"
    lines.to_file(source, layer="contour")
    no_glaciers = geopandas.GeoDataFrame(geometry=[], crs="EPSG:32632")
    monkeypatch.setattr(contours, "CHUNK_FEATURES", 2)

    output = contours.refine(source, tmp_path / "refined.gpkg", 200, no_glaciers)

    refined = geopandas.read_file(output)
    assert sorted(refined["ele"]) == [100, 120, 140, 160, 180]
    assert not refined["glacier"].any()


def test_layer_zooms_match_the_planetiler_contours_profile():
    profile = (
        Path(__file__).parents[2]
        / "profile/src/main/kotlin/io/github/matteosmilz/stonemark/tiles/contours/ContoursProfile.kt"
    )
    text = profile.read_text()
    for layer, (minzoom, maxzoom) in LAYER_ZOOMS.items():
        assert f'"{layer}" to {minzoom}..{maxzoom}' in text
