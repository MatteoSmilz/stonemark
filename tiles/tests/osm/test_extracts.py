from stonemark_tiles.osm import extracts


def test_italy_has_its_neighbours_and_a_margin():
    italia = extracts.load()["italia"]
    assert italia["sources"][0] == "europe/italy"
    assert "europe/switzerland" in italia["sources"]
    assert italia["margin_km"] > 0
    assert "SM" in italia["clip_iso"]
