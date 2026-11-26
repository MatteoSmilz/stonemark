import csv
from pathlib import Path

import numpy
import pandas
from pyproj import Transformer

from stonemark_tiles.search.classes import DEFAULT_MERGE_DISTANCE_M, MERGE_DISTANCE_M, WEIGHTS

METRIC_CRS = "EPSG:32632"
_TO_METERS = Transformer.from_crs("EPSG:4326", METRIC_CRS, always_xy=True)


def load(path: Path) -> pandas.DataFrame:
    frame = pandas.read_csv(
        path, sep="\t", dtype=str, quoting=csv.QUOTE_NONE, keep_default_na=False, na_values=[""]
    )
    for column in ("lon", "lat", "ele", "population", "importance"):
        frame[column] = pandas.to_numeric(frame[column])
    frame["other_names"] = frame["other_names"].fillna("")
    return frame


def select(frame: pandas.DataFrame) -> pandas.DataFrame:
    weights = [WEIGHTS.get(key) for key in zip(frame["layer"], frame["class"], strict=True)]
    frame = frame.assign(weight=weights).dropna(subset=["weight"])
    frame = frame.sort_values(["weight", "importance"], ascending=False)
    frame = frame.drop_duplicates(subset=["osm_type", "osm_id"])
    return merge_nearby(frame).reset_index(drop=True)


def merge_nearby(frame: pandas.DataFrame) -> pandas.DataFrame:
    x, y = _TO_METERS.transform(frame["lon"].to_numpy(), frame["lat"].to_numpy())
    frame = frame.assign(x=x, y=y, name_key=frame["name"].str.casefold())
    keep = []
    for (layer, _, _), group in frame.groupby(["layer", "class", "name_key"], sort=False):
        distance = MERGE_DISTANCE_M.get(layer, DEFAULT_MERGE_DISTANCE_M)
        kept = numpy.empty((0, 2))
        for index, point in zip(group.index, group[["x", "y"]].to_numpy(), strict=True):
            if len(kept) == 0 or numpy.hypot(*(kept - point).T).min() > distance:
                kept = numpy.vstack([kept, point])
                keep.append(index)
    return frame.loc[keep].drop(columns=["x", "y", "name_key"])
