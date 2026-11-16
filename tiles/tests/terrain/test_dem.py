from dataclasses import astuple

import pytest

from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.terrain.dem import find_tiles


def test_find_tiles_sorted(tmp_path):
    (tmp_path / "b.tif").touch()
    (tmp_path / "a.tif").touch()
    (tmp_path / "notes.pdf").touch()
    assert [p.name for p in find_tiles(tmp_path)] == ["a.tif", "b.tif"]


def test_find_tiles_empty_directory(tmp_path):
    with pytest.raises(FileNotFoundError):
        find_tiles(tmp_path)


def test_expanded_bounds():
    bounds = Bounds(7.1, 45.4, 7.5, 45.65).expanded(0.02)
    assert astuple(bounds) == pytest.approx((7.08, 45.38, 7.52, 45.67))
