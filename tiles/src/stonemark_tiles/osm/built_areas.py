from pathlib import Path

import geopandas
import numpy
import pandas as pd
import shapely

from stonemark_tiles.common import config, gdal
from stonemark_tiles.common.bounds import Bounds

RESIDENTIAL_BUFFER_METERS = 50
BUILDING_BUFFER_METERS = 40
MIN_BUILDINGS = 15
MARGIN_DEGREES = 0.02
METRIC_CRS = "EPSG:32632"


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
    return areas.to_crs(METRIC_CRS).buffer(RESIDENTIAL_BUFFER_METERS)


def building_clusters(buildings: geopandas.GeoDataFrame) -> geopandas.GeoSeries:
    if buildings.empty:
        return geopandas.GeoSeries([], crs=METRIC_CRS)
    metric = buildings.to_crs(METRIC_CRS).geometry
    merged = metric.buffer(BUILDING_BUFFER_METERS).union_all()
    clusters = geopandas.GeoSeries(shapely.get_parts(merged), crs=METRIC_CRS)
    _, cluster_index = clusters.sindex.query(metric.centroid, predicate="within")
    counts = numpy.bincount(cluster_index, minlength=len(clusters))
    return clusters[counts >= MIN_BUILDINGS].reset_index(drop=True)


def write_wkt(areas: geopandas.GeoSeries, output: Path) -> Path:
    in_degrees = areas.to_crs("EPSG:4326")
    output.write_text(
        "".join(f"{geometry.wkt}\n" for geometry in in_degrees if not geometry.is_empty)
    )
    return output


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    work_dir = config.BUILD_DIR / name
    residential = extract(
        osm_file, bounds, "landuse = 'residential'", work_dir / "residential.gpkg"
    )
    buildings = extract(
        osm_file, bounds, "building IS NOT NULL AND building <> 'no'", work_dir / "buildings.gpkg"
    )
    areas = pd.concat(
        [
            residential_areas(geopandas.read_file(residential)),
            building_clusters(geopandas.read_file(buildings)),
        ],
        ignore_index=True,
    )
    return write_wkt(geopandas.GeoSeries(areas, crs=METRIC_CRS), work_dir / "built-areas.wkt")
