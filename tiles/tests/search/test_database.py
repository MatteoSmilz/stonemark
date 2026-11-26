import sqlite3
from contextlib import closing

import pandas

from stonemark_tiles.search.database import write


def search(path, query):
    with closing(sqlite3.connect(path)) as db:
        return [
            row[0]
            for row in db.execute(
                "SELECT feature.name FROM feature_search JOIN feature ON feature.id = feature_search.rowid "
                "WHERE feature_search MATCH ? ORDER BY feature.name",
                (query,),
            )
        ]


def test_names_are_found_by_prefix_without_accents_and_by_other_names(tmp_path):
    features = pandas.DataFrame(
        {
            "osm_type": ["n", "n", "n"],
            "osm_id": [1, 2, 3],
            "layer": ["place", "peak", "place"],
            "class": ["village", "peak", "village"],
            "name": ["Gressoney-Saint-Jean", "Mont Blanc / Monte Bianco", "Château"],
            "other_names": ["", "Monte Bianco|Mont Blanc", ""],
            "lon": [7.82, 6.86, 7.0],
            "lat": [45.77, 45.83, 45.0],
            "ele": [None, 4807, None],
            "population": [800, None, None],
            "weight": [80, 75, 80],
            "importance": [1, 2, 3],
        }
    )
    path = write(features, "valle-d-aosta", tmp_path / "valle-d-aosta.sqlite")

    assert search(path, "gresso*") == ["Gressoney-Saint-Jean"]
    assert search(path, "bianco") == ["Mont Blanc / Monte Bianco"]
    assert search(path, "chateau") == ["Château"]
