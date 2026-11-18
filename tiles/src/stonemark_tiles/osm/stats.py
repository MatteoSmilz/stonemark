from pathlib import Path

import pandas as pd


def load(path: Path) -> pd.DataFrame:
    return pd.read_csv(path, sep="\t")


def max_kb_by_layer(stats: pd.DataFrame) -> pd.DataFrame:
    table = stats.pivot_table(index="layer", columns="z", values="layer_bytes", aggfunc="max")
    return (table / 1024).round(0).fillna(0).astype(int)


def max_kb_by_zoom(stats: pd.DataFrame) -> pd.Series:
    tiles = stats.drop_duplicates(["z", "x", "y"])
    return (tiles.groupby("z")["archived_tile_bytes"].max() / 1024).round(0).astype(int)
