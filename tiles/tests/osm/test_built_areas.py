import geopandas
from shapely import wkt
from shapely.geometry import Polygon, box

from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.osm.built_areas import (
    CELL_DEGREES,
    METRIC_CRS,
    MIN_BUILDINGS,
    building_clusters,
    cells,
    lighten,
    residential_areas,
    write_wkt,
)


def houses(count, x0=500_000, y0=5_100_000, spacing=30):
    return geopandas.GeoDataFrame(
        geometry=[box(x0 + i * spacing, y0, x0 + i * spacing + 10, y0 + 10) for i in range(count)],
        crs=METRIC_CRS,
    )


def test_a_village_of_houses_is_one_built_area():
    clusters = building_clusters(houses(MIN_BUILDINGS + 5))
    assert len(clusters) == 1


def test_a_few_isolated_buildings_are_not_a_village():
    assert building_clusters(houses(3)).empty


def test_far_apart_buildings_do_not_merge():
    scattered = houses(MIN_BUILDINGS + 5, spacing=200)
    assert building_clusters(scattered).empty


def test_residential_areas_are_buffered():
    village = geopandas.GeoDataFrame(
        geometry=[box(500_000, 5_100_000, 500_100, 5_100_100)], crs=METRIC_CRS
    )
    area = residential_areas(village).iloc[0]
    assert area.contains(box(499_970, 5_099_970, 500_130, 5_100_130))
    assert not area.contains(box(499_940, 5_099_940, 500_160, 5_100_160))


def test_areas_are_written_in_degrees(tmp_path):
    output = write_wkt(building_clusters(houses(MIN_BUILDINGS + 5)), tmp_path / "built-areas.wkt")
    area = wkt.loads(output.read_text().splitlines()[0])
    assert 8 < area.centroid.x < 10 and 45 < area.centroid.y < 47


def test_no_areas_means_an_empty_file(tmp_path):
    empty = geopandas.GeoSeries([], crs=METRIC_CRS)
    assert write_wkt(empty, tmp_path / "built-areas.wkt").read_text() == ""


def test_cells_cover_the_bounds_without_gaps():
    bounds = Bounds(7.0, 45.0, 7.25, 45.15)
    grid = cells(bounds)
    assert len(grid) == 3 * 2
    assert min(cell.west for cell in grid) == bounds.west
    assert max(cell.east for cell in grid) == bounds.east
    assert max(cell.north for cell in grid) == bounds.north
    assert all(cell.east - cell.west <= CELL_DEGREES + 1e-9 for cell in grid)


def test_lightened_areas_lose_their_holes():
    outer = [(500_000, 5_100_000), (500_500, 5_100_000), (500_500, 5_100_500), (500_000, 5_100_500)]
    courtyard = [
        (500_200, 5_100_200),
        (500_300, 5_100_200),
        (500_300, 5_100_300),
        (500_200, 5_100_300),
    ]
    areas = geopandas.GeoSeries([Polygon(outer, [courtyard])], crs=METRIC_CRS)

    lightened = lighten(areas).iloc[0]

    assert len(lightened.interiors) == 0
    assert lightened.area == 500 * 500
