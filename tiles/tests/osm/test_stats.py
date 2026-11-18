import pandas as pd

from stonemark_tiles.osm.stats import max_kb_by_layer, max_kb_by_zoom


def sample():
    return pd.DataFrame(
        {
            "z": [12, 12, 12, 13],
            "x": [1, 1, 2, 5],
            "y": [1, 1, 2, 5],
            "layer": ["landcover", "trail", "landcover", "landcover"],
            "layer_bytes": [4096, 1024, 8192, 2048],
            "archived_tile_bytes": [3072, 3072, 5120, 1024],
        }
    )


def test_max_by_layer_and_zoom():
    table = max_kb_by_layer(sample())
    assert table.loc["landcover", 12] == 8
    assert table.loc["landcover", 13] == 2
    assert table.loc["trail", 12] == 1
    assert table.loc["trail", 13] == 0


def test_max_tile_by_zoom_counts_each_tile_once():
    assert max_kb_by_zoom(sample()).to_dict() == {12: 5, 13: 1}
