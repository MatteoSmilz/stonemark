import math
from collections.abc import Iterator
from pathlib import Path

import geopandas
import numpy
import shapely

from stonemark_tiles.common import cache, config, gdal
from stonemark_tiles.common.bounds import Bounds

RESIDENTIAL_BUFFER_METERS = 50
BUILDING_BUFFER_METERS = 40
MIN_BUILDINGS = 15
MARGIN_DEGREES = 0.02
METRIC_CRS = "EPSG:32632"
CELL_DEGREES = 0.1
CELL_MARGIN_DEGREES = 0.01
QUAD_SEGMENTS = 2
SIMPLIFY_METERS = 10
WKT_DECIMALS = 6


def extract(osm_file: Path, bounds: Bounds, where: str, output: Path) -> Path:
    area = bounds.expanded(MARGIN_DEGREES)
    output.unlink(missing_ok=True)
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "GPKG",
            "-spat",
            str(area.west),
            str(area.south),
            str(area.east),
            str(area.north),
            "-where",
            where,
            "-nln",
            output.stem,
            str(output),
            str(osm_file),
            "multipolygons",
        ]
    )
    return output


def residential_areas(areas: geopandas.GeoDataFrame) -> geopandas.GeoSeries:
    if areas.empty:
        return geopandas.GeoSeries([], crs=METRIC_CRS)
    return areas.to_crs(METRIC_CRS).buffer(RESIDENTIAL_BUFFER_METERS, quad_segs=QUAD_SEGMENTS)


def building_clusters(buildings: geopandas.GeoDataFrame) -> geopandas.GeoSeries:
    if buildings.empty:
        return geopandas.GeoSeries([], crs=METRIC_CRS)
    metric = buildings.to_crs(METRIC_CRS).geometry
    merged = metric.buffer(BUILDING_BUFFER_METERS, quad_segs=QUAD_SEGMENTS).union_all()
    clusters = geopandas.GeoSeries(shapely.get_parts(merged), crs=METRIC_CRS)
    _, cluster_index = clusters.sindex.query(metric.centroid, predicate="within")
    counts = numpy.bincount(cluster_index, minlength=len(clusters))
    return clusters[counts >= MIN_BUILDINGS].reset_index(drop=True)


def lighten(areas: geopandas.GeoSeries) -> geopandas.GeoSeries:
    if areas.empty:
        return areas
    exteriors = areas.apply(without_holes)
    return geopandas.GeoSeries(exteriors, crs=areas.crs).simplify(SIMPLIFY_METERS)


def without_holes(geometry):
    if geometry.geom_type == "Polygon":
        return shapely.Polygon(geometry.exterior)
    if geometry.geom_type == "MultiPolygon":
        return shapely.MultiPolygon([shapely.Polygon(part.exterior) for part in geometry.geoms])
    return geometry


def cells(bounds: Bounds) -> list[Bounds]:
    columns = math.ceil((bounds.east - bounds.west) / CELL_DEGREES)
    rows = math.ceil((bounds.north - bounds.south) / CELL_DEGREES)
    return [
        Bounds(
            bounds.west + column * CELL_DEGREES,
            bounds.south + row * CELL_DEGREES,
            min(bounds.west + (column + 1) * CELL_DEGREES, bounds.east),
            min(bounds.south + (row + 1) * CELL_DEGREES, bounds.north),
        )
        for column in range(columns)
        for row in range(rows)
    ]


def building_clusters_by_cell(
    buildings_file: Path, bounds: Bounds
) -> Iterator[geopandas.GeoSeries]:
    for cell in cells(bounds):
        area = cell.expanded(CELL_MARGIN_DEGREES)
        buildings = geopandas.read_file(
            buildings_file, bbox=(area.west, area.south, area.east, area.north)
        )
        clusters = building_clusters(buildings)
        if clusters.empty:
            continue
        centers = clusters.centroid.to_crs("EPSG:4326")
        inside = (
            (centers.x >= cell.west)
            & (centers.x < cell.east)
            & (centers.y >= cell.south)
            & (centers.y < cell.north)
        )
        yield clusters[inside.to_numpy()]


def wkt_lines(areas: geopandas.GeoSeries) -> Iterator[str]:
    for geometry in areas.to_crs("EPSG:4326"):
        if not geometry.is_empty:
            yield shapely.to_wkt(geometry, rounding_precision=WKT_DECIMALS, trim=True) + "\n"


def write_wkt(areas: geopandas.GeoSeries, output: Path) -> Path:
    output.write_text("".join(wkt_lines(areas)))
    return output


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    output = work_dir / "built-areas.wkt"
    if cache.is_fresh(output, osm_file, Path(__file__)):
        return output
    residential = extract(
        osm_file, bounds, "landuse = 'residential'", work_dir / "residential.gpkg"
    )
    buildings = extract(
        osm_file, bounds, "building IS NOT NULL AND building <> 'no'", work_dir / "buildings.gpkg"
    )
    with cache.completed(output) as temporary, temporary.open("w") as file:
        file.writelines(wkt_lines(lighten(residential_areas(geopandas.read_file(residential)))))
        for clusters in building_clusters_by_cell(buildings, bounds.expanded(MARGIN_DEGREES)):
            file.writelines(wkt_lines(lighten(clusters)))
    return output
