import gzip
import json
import struct
import unicodedata
from collections import defaultdict
from pathlib import Path

import pandas

from stonemark_tiles.search import classes

MAGIC = b"SMSI"
FORMAT_VERSION = 1
HEADER = struct.Struct("<4sIQ")
MIN_PREFIX = 3
MAX_SHARD_BYTES = 200 * 1024
COLUMNS = [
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
    "weight",
    "importance",
]
NAME, OTHER_NAMES, LAYER, IMPORTANCE = 3, 4, 1, 10

Row = list


def words(text: str) -> list[str]:
    plain = "".join(
        char for char in unicodedata.normalize("NFD", text) if not unicodedata.combining(char)
    )
    result, current = [], []
    for char in plain.lower():
        if char.isalnum():
            current.append(char)
        elif current:
            result.append("".join(current))
            current = []
    if current:
        result.append("".join(current))
    return result


def write(features: pandas.DataFrame, path: Path, max_shard_bytes: int = MAX_SHARD_BYTES) -> dict:
    rows = _rows(features)
    shards = _shards(rows, max_shard_bytes)

    data = bytearray()
    positions = {}
    for prefix in sorted(shards):
        positions[prefix] = [len(data), len(shards[prefix])]
        data += shards[prefix]
    directory = {
        "classes": classes.LABELS,
        "importance": _importance_ranges(rows),
        "shards": positions,
    }
    encoded = _gzip(json.dumps(directory, sort_keys=True, ensure_ascii=False))

    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_suffix(".tmp.idx")
    with temporary.open("wb") as out:
        out.write(HEADER.pack(MAGIC, FORMAT_VERSION, len(encoded)))
        out.write(encoded)
        out.write(data)
    temporary.replace(path)
    sizes = [length for _, length in positions.values()]
    return {
        "rows": len(rows),
        "shards": len(shards),
        "largest": max(sizes, default=0),
        "bytes": path.stat().st_size,
    }


def lookup(path: Path, word: str) -> list[Row]:
    data = path.read_bytes()
    directory = _directory(data)
    start = HEADER.size + HEADER.unpack_from(data, 0)[2]
    for length in range(len(word), MIN_PREFIX - 1, -1):
        if (position := directory["shards"].get(word[:length])) is not None:
            offset, size = position
            return json.loads(gzip.decompress(data[start + offset : start + offset + size]))
    return []


def directory(path: Path) -> dict:
    return _directory(path.read_bytes())


def _directory(data: bytes) -> dict:
    magic, version, length = HEADER.unpack_from(data, 0)
    if magic != MAGIC or version != FORMAT_VERSION:
        raise ValueError(f"indice nazionale: formato {magic!r} {version} non riconosciuto")
    return json.loads(gzip.decompress(data[HEADER.size : HEADER.size + length]))


def _rows(features: pandas.DataFrame) -> list[Row]:
    missing = [column for column in COLUMNS if column not in features.columns]
    if missing:
        raise ValueError(
            f"indice nazionale: mancano le colonne {missing}; ci sono {list(features.columns)}"
        )
    rows = []
    for item in features[COLUMNS].itertuples(index=False, name=None):
        (
            osm_type,
            osm_id,
            layer,
            kind,
            name,
            other_names,
            lon,
            lat,
            ele,
            population,
            weight,
            importance,
        ) = item
        rows.append(
            [
                f"{osm_type}{osm_id}",
                layer,
                kind,
                name,
                [other for other in str(other_names or "").split("|") if other],
                round(float(lon), 5),
                round(float(lat), 5),
                None if pandas.isna(ele) else int(ele),
                None if pandas.isna(population) else int(population),
                int(weight),
                int(importance),
            ]
        )
    rows.sort(key=lambda row: (row[0], row[NAME]))
    return rows


def _importance_ranges(rows: list[Row]) -> dict[str, list[int]]:
    ranges: dict[str, list[int]] = {}
    for row in rows:
        low, high = ranges.setdefault(row[LAYER], [row[IMPORTANCE], row[IMPORTANCE]])
        ranges[row[LAYER]] = [min(low, row[IMPORTANCE]), max(high, row[IMPORTANCE])]
    return ranges


def _row_words(row: Row) -> set[str]:
    names = [row[NAME], *row[OTHER_NAMES]]
    return {word for name in names for word in words(name) if len(word) >= MIN_PREFIX}


def _shards(rows: list[Row], max_bytes: int) -> dict[str, bytes]:
    entries: dict[str, list[tuple[str, int]]] = defaultdict(list)
    for index, row in enumerate(rows):
        for word in _row_words(row):
            entries[word[:MIN_PREFIX]].append((word, index))

    shards: dict[str, bytes] = {}
    pending = sorted(entries.items())
    while pending:
        prefix, items = pending.pop()
        encoded = _encode(rows, items)
        if len(encoded) <= max_bytes or all(len(word) == len(prefix) for word, _ in items):
            shards[prefix] = encoded
            continue
        children: dict[str, list[tuple[str, int]]] = defaultdict(list)
        exact = []
        for word, index in items:
            if len(word) > len(prefix):
                children[word[: len(prefix) + 1]].append((word, index))
            else:
                exact.append((word, index))
        if exact:
            shards[prefix] = _encode(rows, exact)
        pending.extend(sorted(children.items()))
    return shards


def _encode(rows: list[Row], items: list[tuple[str, int]]) -> bytes:
    indexes = sorted({index for _, index in items})
    return _gzip(
        json.dumps([rows[index] for index in indexes], ensure_ascii=False, separators=(",", ":"))
    )


def _gzip(text: str) -> bytes:
    return gzip.compress(text.encode(), compresslevel=9, mtime=0)
