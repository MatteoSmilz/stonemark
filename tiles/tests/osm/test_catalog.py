import numpy
from shapely.geometry import Polygon, box

from stonemark_tiles.osm.catalog import (
    EXPECTED_ZOOMS,
    existing_version,
    freeze,
    label_point,
    tile_bounds,
    zoom_problems,
)


def test_bounds_of_the_whole_world_tile():
    west, south, east, north = tile_bounds(numpy.array([0]), numpy.array([0]), numpy.array([0]))
    assert west[0] == -180 and east[0] == 180
    assert round(north[0], 4) == 85.0511 and round(south[0], 4) == -85.0511


def test_a_tile_in_the_alps_contains_aosta():
    x, y = 532, 365
    west, south, east, north = tile_bounds(numpy.array([10]), numpy.array([x]), numpy.array([y]))
    assert box(west[0], south[0], east[0], north[0]).contains(box(7.32, 45.74, 7.321, 45.741))


def test_complete_files_pass_and_a_hillshade_with_only_zoom_14_is_stopped():
    assert zoom_problems(dict(EXPECTED_ZOOMS)) == []
    broken = {**EXPECTED_ZOOMS, "hillshade": (14, 14)}
    problems = zoom_problems(broken)
    assert len(problems) == 1 and "hillshade" in problems[0]


def test_expected_zooms_follow_the_pipeline():
    assert EXPECTED_ZOOMS["hillshade"] == (8, 14)
    assert EXPECTED_ZOOMS["contours"] == (11, 13)


def test_the_same_files_keep_the_name_of_their_first_publication(tmp_path):
    (tmp_path / "2026-11-27-903d7748").mkdir()
    (tmp_path / "2026-11-28-511a8c59").mkdir()
    assert existing_version(tmp_path, "903d7748") == "2026-11-27-903d7748"
    assert existing_version(tmp_path, "aaaaaaaa") is None


def test_a_published_file_keeps_its_content_when_the_pipeline_replaces_it(tmp_path):
    source = tmp_path / "osm.pmtiles"
    source.write_text("prima")
    published = tmp_path / "publish" / "v1" / "osm.pmtiles"
    freeze(source, published)

    replacement = tmp_path / "osm.tmp.pmtiles"
    replacement.write_text("dopo")
    replacement.replace(source)

    assert published.read_text() == "prima"
    assert source.read_text() == "dopo"


def test_the_label_of_an_arc_shaped_zone_is_inside_it():
    arc = Polygon([(0, 0), (10, 0), (10, 10), (8, 10), (8, 2), (2, 2), (2, 10), (0, 10)])
    lon, lat = label_point(arc)
    assert arc.contains(__import__("shapely").geometry.Point(lon, lat))
