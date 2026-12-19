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