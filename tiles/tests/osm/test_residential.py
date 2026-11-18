import geopandas
from shapely import wkt
from shapely.geometry import box

from stonemark_tiles.osm.residential import to_wkt


def test_areas_are_buffered_and_written_as_wkt(tmp_path):
    village = box(12.30, 46.60, 12.31, 46.61)
    source = tmp_path / "residential.gpkg"
    geopandas.GeoDataFrame(geometry=[village], crs="EPSG:4326").to_file(source, layer="residential")

    output = to_wkt(source, tmp_path / "residential.wkt")

    lines = output.read_text().splitlines()
    assert len(lines) == 1
    area = wkt.loads(lines[0])
    assert area.contains(village)
    assert 0.0004 < area.bounds[3] - village.bounds[3] < 0.0006 * 2


def test_no_areas_means_an_empty_file(tmp_path):
    source = tmp_path / "residential.gpkg"
    geopandas.GeoDataFrame(geometry=[], crs="EPSG:4326").to_file(source, layer="residential")
    assert to_wkt(source, tmp_path / "residential.wkt").read_text() == ""
