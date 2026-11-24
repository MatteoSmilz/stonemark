import geopandas
from shapely.geometry import Polygon

from stonemark_tiles.common.boundaries import iso_condition, write_poly


def test_poly_file_has_outer_ring_and_hole(tmp_path):
    outer = [(7.0, 45.5), (7.9, 45.5), (7.9, 46.0), (7.0, 46.0), (7.0, 45.5)]
    hole = [(7.3, 45.7), (7.4, 45.7), (7.4, 45.8), (7.3, 45.8), (7.3, 45.7)]
    boundary = tmp_path / "boundary.gpkg"
    geopandas.GeoDataFrame(geometry=[Polygon(outer, [hole])], crs="EPSG:4326").to_file(boundary)

    lines = write_poly(boundary, tmp_path / "boundary.poly", "prova").read_text().splitlines()

    assert lines[0] == "prova"
    assert lines[1] == "1"
    assert "!2" in lines
    assert lines.count("END") == 3
    assert lines[-1] == "END"


def test_regions_and_countries_use_their_iso_key():
    assert '"ISO3166-2"=>"IT-23"' in iso_condition("IT-23")
    assert '"ISO3166-1"=>"SM"' in iso_condition("SM")
