import pandas

from stonemark_tiles.search.names import select


def frame(rows):
    columns = [
        "osm_type",
        "osm_id",
        "layer",
        "class",
        "name",
        "other_names",
        "lon",
        "lat",
        "ele",
        "population",
        "importance",
    ]
    return pandas.DataFrame(rows, columns=columns)


def test_excluded_classes_and_duplicate_ids_are_dropped():
    selected = select(
        frame(
            [
                ["n", 1, "peak", "peak", "Mont Blanc", "", 6.865, 45.832, 4807, None, 100],
                ["n", 1, "poi", "viewpoint", "Mont Blanc", "", 6.865, 45.832, 4807, None, 11],
                ["n", 2, "poi", "bus_stop", "Via Grivola", "", 7.30, 45.73, None, None, 4],
            ]
        )
    )
    assert list(zip(selected["layer"], selected["class"])) == [("peak", "peak")]


def test_close_parts_of_a_stream_become_one_and_far_ones_stay():
    selected = select(
        frame(
            [
                ["w", 1, "waterway", "stream", "Rio Secco", "", 7.000, 45.000, None, None, 2],
                ["w", 2, "waterway", "stream", "rio secco", "", 7.010, 45.000, None, None, 2],
                ["w", 3, "waterway", "stream", "Rio Secco", "", 7.500, 45.000, None, None, 2],
            ]
        )
    )
    assert sorted(selected["osm_id"]) == [1, 3]
