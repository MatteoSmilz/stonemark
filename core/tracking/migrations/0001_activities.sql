CREATE TABLE activity (
    id INTEGER PRIMARY KEY,
    started_ms INTEGER NOT NULL,
    ended_ms INTEGER,
    name TEXT
);

CREATE TABLE point (
    activity INTEGER NOT NULL REFERENCES activity(id) ON DELETE CASCADE,
    time_ms INTEGER NOT NULL,
    lat REAL NOT NULL,
    lon REAL NOT NULL,
    accuracy_m REAL,
    gps_ele_m REAL,
    speed_mps REAL,
    PRIMARY KEY (activity, time_ms)
) WITHOUT ROWID;

CREATE TABLE pressure (
    activity INTEGER NOT NULL REFERENCES activity(id) ON DELETE CASCADE,
    time_ms INTEGER NOT NULL,
    hpa REAL NOT NULL,
    PRIMARY KEY (activity, time_ms)
) WITHOUT ROWID;

CREATE TABLE pause (
    activity INTEGER NOT NULL REFERENCES activity(id) ON DELETE CASCADE,
    start_ms INTEGER NOT NULL,
    end_ms INTEGER,
    PRIMARY KEY (activity, start_ms)
) WITHOUT ROWID;