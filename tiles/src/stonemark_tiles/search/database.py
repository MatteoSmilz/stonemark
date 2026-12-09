import sqlite3
from contextlib import closing
from pathlib import Path

import pandas

from stonemark_tiles.search import classes

SCHEMA = 1

DDL = """
CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL);
CREATE TABLE feature (
    id INTEGER PRIMARY KEY,
    osm TEXT NOT NULL,
    layer TEXT NOT NULL,
    class TEXT NOT NULL,
    name TEXT NOT NULL,
    other_names TEXT NOT NULL,
    lon REAL NOT NULL,
    lat REAL NOT NULL,
    ele INTEGER,
    population INTEGER,
    weight INTEGER NOT NULL,
    importance INTEGER NOT NULL
);
CREATE VIRTUAL TABLE feature_search USING fts5(
    name,
    other_names,
    content = 'feature',
    content_rowid = 'id',
    tokenize = 'unicode61 remove_diacritics 2',
    prefix = '2 3 4'
);
CREATE TABLE classes (class TEXT PRIMARY KEY, label TEXT NOT NULL);
"""

INSERT = """
INSERT INTO feature (osm, layer, class, name, other_names, lon, lat, ele, population, weight, importance)
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
"""


def write(frame: pandas.DataFrame, zone_id: str, output: Path) -> Path:
    output.parent.mkdir(parents=True, exist_ok=True)
    temporary = output.with_name(output.name + ".tmp")
    temporary.unlink(missing_ok=True)
    with closing(sqlite3.connect(temporary)) as db:
        db.executescript(DDL)
        db.executemany(
            "INSERT INTO metadata VALUES (?, ?)", [("schema", str(SCHEMA)), ("zone", zone_id)]
        )
        db.executemany("INSERT INTO classes VALUES (?, ?)", sorted(classes.LABELS.items()))
        db.executemany(INSERT, rows(frame))
        db.execute("INSERT INTO feature_search (feature_search) VALUES ('rebuild')")
        db.execute("INSERT INTO feature_search (feature_search) VALUES ('optimize')")
        db.commit()
        db.execute("VACUUM")
    temporary.replace(output)
    return output


def rows(frame: pandas.DataFrame):
    for item in frame.itertuples(index=False):
        yield (
            f"{item.osm_type}{item.osm_id}",
            item.layer,
            item._3,
            item.name,
            item.other_names,
            item.lon,
            item.lat,
            None if pandas.isna(item.ele) else int(item.ele),
            None if pandas.isna(item.population) else int(item.population),
            int(item.weight),
            int(item.importance),
        )
