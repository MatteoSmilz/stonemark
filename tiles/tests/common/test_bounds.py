import pytest

from stonemark_tiles.common.bounds import Bounds


def test_parse_valid_bounds():
    bounds = Bounds.parse("7.10,45.40,7.50,45.65")
    assert bounds == Bounds(7.10, 45.40, 7.50, 45.65)
    assert str(bounds) == "7.1,45.4,7.5,45.65"


def test_parse_rejects_wrong_count():
    with pytest.raises(ValueError):
        Bounds.parse("7.1,45.4,7.5")


def test_parse_rejects_inverted_latitudes():
    with pytest.raises(ValueError):
        Bounds.parse("7.1,45.65,7.5,45.4")
