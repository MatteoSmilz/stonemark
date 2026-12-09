from shapely.geometry import Point, box

from stonemark_tiles.groups.shapes import Group, areas
from stonemark_tiles.groups.wikidata import Peak

LIMIT = box(9.0, 45.0, 11.0, 47.0)


def peaks_around(prefix: str, lon: float, lat: float, count: int = 5) -> list[Peak]:
    return [
        Peak(f"{prefix}{i}", None, lon + i * 0.01, lat + (i % 2) * 0.01, 2000.0)
        for i in range(count)
    ]


def test_neighbouring_groups_do_not_overlap_and_the_parent_contains_them():
    west = peaks_around("w", 9.9, 46.0)
    east = peaks_around("e", 10.1, 46.0)
    groups = [
        Group("all", "Tutte", None),
        Group("west", "Ovest", "all"),
        Group("east", "Est", "all"),
    ]
    shapes = areas(groups, {"west": west, "east": east, "all": west + east}, LIMIT)

    assert shapes["west"].intersection(shapes["east"]).area < 1e-6
    assert shapes["west"].union(shapes["east"]).difference(shapes["all"]).area < 1e-6
    assert shapes["all"].geom_type == "Polygon"


def test_a_group_stays_within_reach_of_its_peaks():
    shapes = areas([Group("only", "Solo", None)], {"only": peaks_around("p", 10.0, 46.0)}, LIMIT)
    minx, miny, maxx, maxy = shapes["only"].bounds
    assert maxx - minx < 0.04 + 2 * 0.07
    assert maxy - miny < 0.01 + 2 * 0.05


def test_a_far_away_peak_is_dropped():
    lonely = [*peaks_around("p", 10.0, 46.0), Peak("far", "Lontana", 10.9, 46.9, 3000.0)]
    shapes = areas([Group("only", "Solo", None)], {"only": lonely}, LIMIT)
    assert shapes["only"].bounds[2] < 10.5


def test_two_peaks_on_the_same_spot_become_one():
    twins = [*peaks_around("p", 10.0, 46.0), Peak("twin", "Gemella", 10.0, 46.0, 2000.0)]
    shapes = areas([Group("only", "Solo", None)], {"only": twins}, LIMIT)
    assert not shapes["only"].is_empty


def test_a_peak_in_two_unrelated_groups_goes_to_the_nearer_one():
    shared = Peak("shared", "Contesa", 9.95, 46.0, 2500.0)
    groups = [Group("west", "Ovest", None), Group("east", "Est", None)]
    shapes = areas(
        groups,
        {
            "west": [shared, *peaks_around("w", 9.9, 46.0)],
            "east": [shared, *peaks_around("e", 10.2, 46.0)],
        },
        LIMIT,
    )
    assert shapes["west"].contains(Point(9.95, 46.0))
    assert not shapes["east"].contains(Point(9.95, 46.0))


def test_two_clusters_close_together_become_one_piece():
    near = [*peaks_around("a", 10.0, 46.0), *peaks_around("b", 10.16, 46.0)]
    shapes = areas([Group("only", "Solo", None)], {"only": near}, LIMIT)
    assert shapes["only"].geom_type == "Polygon"


def test_a_small_island_goes_to_the_group_around_it():
    big = peaks_around("big", 10.0, 46.0, count=30)
    island = Peak("lost", "Persa", 10.15, 46.005, 2000.0)
    groups = [Group("big", "Grande", None), Group("other", "Altro", None)]
    shapes = areas(groups, {"big": big, "other": [island, *peaks_around("o", 10.5, 46.0)]}, LIMIT)
    assert shapes["big"].contains(Point(10.15, 46.005))


def test_two_far_clusters_are_joined_by_a_bridge():
    groups = [Group("split", "Diviso", None), Group("middle", "In mezzo", None)]
    peaks = {
        "split": [*peaks_around("a", 10.0, 46.0), *peaks_around("b", 10.4, 46.0)],
        "middle": peaks_around("m", 10.2, 46.0),
    }
    shapes = areas(groups, peaks, LIMIT)
    assert shapes["split"].geom_type == "Polygon"


def test_a_cut_along_the_border_leaves_only_polygons():
    from shapely.geometry import GeometryCollection, LineString

    from stonemark_tiles.groups.shapes import _polygonal

    mixed = GeometryCollection([box(0, 0, 1, 1), LineString([(2, 0), (3, 0)])])
    assert _polygonal(mixed).geom_type == "Polygon"
