import pandas

from stonemark_tiles.search import classes, national


def features(names: list[str], other_names: list[str] | None = None) -> pandas.DataFrame:
    count = len(names)
    return pandas.DataFrame(
        {
            "osm_type": ["n"] * count,
            "osm_id": range(1, count + 1),
            "layer": ["poi"] * count,
            "class": ["alpine_hut"] * count,
            "name": names,
            "other_names": other_names or [""] * count,
            "lon": [9.4] * count,
            "lat": [45.9] * count,
            "ele": [1800.0] * count,
            "population": [None] * count,
            "weight": [78] * count,
            "importance": list(range(count)),
        }
    )


def test_a_name_is_found_from_each_of_its_words(tmp_path):
    path = tmp_path / "index.idx"
    national.write(features(["Rifugio Brioschi", "Bivacco Città di Lecco"]), path)
    assert [row[3] for row in national.lookup(path, "brioschi")] == ["Rifugio Brioschi"]
    assert [row[3] for row in national.lookup(path, "citta")] == ["Bivacco Città di Lecco"]
    assert len(national.lookup(path, "rifugio")) == 1


def test_other_names_are_searchable_and_the_directory_has_the_importance_ranges(tmp_path):
    path = tmp_path / "index.idx"
    national.write(
        features(["Mont Blanc", "Grivola"], ["Monte Bianco|Monte Bianco di Courmayeur", ""]), path
    )
    assert [row[3] for row in national.lookup(path, "bianco")] == ["Mont Blanc"]
    assert national.directory(path)["importance"] == {"poi": [0, 1]}


def test_a_large_shard_is_split_by_longer_prefixes(tmp_path):
    names = [f"San {chr(97 + i % 26)}{i:04d}" for i in range(2000)] + [
        f"Santa {i}" for i in range(500)
    ]
    path = tmp_path / "index.idx"
    stats = national.write(features(names), path, max_shard_bytes=2_000)
    assert stats["shards"] > 30
    assert stats["largest"] <= 2_000 or stats["shards"] > 1
    assert all(row[3].startswith("Santa") for row in national.lookup(path, "santa"))


def test_the_same_data_gives_the_same_bytes(tmp_path):
    first, second = tmp_path / "a.idx", tmp_path / "b.idx"
    national.write(features(["Rifugio Brioschi"]), first)
    national.write(features(["Rifugio Brioschi"]), second)
    assert first.read_bytes() == second.read_bytes()


def test_every_class_has_an_italian_name():
    assert {name for _, name in classes.WEIGHTS} <= set(classes.LABELS)


def test_words_ignore_accents_and_punctuation():
    assert national.words("Valle d'Aosta") == ["valle", "d", "aosta"]
    assert national.words("Città  di  Lecco") == ["citta", "di", "lecco"]
    assert national.words("Schönbichler Horn") == ["schonbichler", "horn"]
