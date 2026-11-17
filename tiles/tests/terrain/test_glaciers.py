import geopandas
from shapely.geometry import GeometryCollection, LineString, box

from stonemark_tiles.terrain.glaciers import split

GLACIER = box(10, 10, 20, 20)


def lines(*geometries):
    return geopandas.GeoDataFrame({"ele": [3000] * len(geometries)}, geometry=list(geometries))


def test_a_line_crossing_a_glacier_is_split_in_three():
    result = split(lines(LineString([(0, 15), (30, 15)])), GLACIER)
    assert len(result) == 3
    assert sorted(result["glacier"]) == [False, False, True]
    on_ice = result[result["glacier"]].geometry.iloc[0]
    assert on_ice.length == 10


def test_a_line_far_from_glaciers_is_untouched():
    far = LineString([(0, 0), (5, 0)])
    result = split(lines(far), GLACIER)
    assert len(result) == 1
    assert not result["glacier"].iloc[0]
    assert result.geometry.iloc[0].equals(far)


def test_attributes_are_kept():
    result = split(lines(LineString([(0, 15), (30, 15)])), GLACIER)
    assert set(result["ele"]) == {3000}


def test_no_glaciers_means_no_ice():
    result = split(lines(LineString([(0, 15), (30, 15)])), GeometryCollection())
    assert list(result["glacier"]) == [False]
