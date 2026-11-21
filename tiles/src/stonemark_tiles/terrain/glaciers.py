from pathlib import Path

import geopandas
import pandas as pd
import shapely
from shapely.geometry import GeometryCollection
from shapely.geometry.base import BaseGeometry

from stonemark_tiles.common import gdal
from stonemark_tiles.common.bounds import Bounds


def extract(osm_file: Path, bounds: Bounds, output: Path) -> Path:
    output.unlink(missing_ok=True)
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "GPKG",
            "-spat",
            str(bounds.west),
            str(bounds.south),
            str(bounds.east),
            str(bounds.north),
            "-where",
            "natural = 'glacier'",
            "-nln",
            "glacier",
            str(output),
            str(osm_file),
            "multipolygons",
        ]
    )
    return output


def load(glaciers_file: Path, crs) -> geopandas.GeoDataFrame:
    glaciers = geopandas.read_file(glaciers_file)
    if glaciers.empty:
        return glaciers
    return glaciers.to_crs(crs).explode(index_parts=False).reset_index(drop=True)[["geometry"]]


def union(glaciers_file: Path, crs) -> BaseGeometry:
    glaciers = geopandas.read_file(glaciers_file)
    if glaciers.empty:
        return GeometryCollection()
    return glaciers.to_crs(crs).union_all()


def split(lines: geopandas.GeoDataFrame, glaciers) -> geopandas.GeoDataFrame:
    glaciers = as_frame(glaciers, lines.crs)
    lines = lines.reset_index(drop=True)
    if glaciers.empty:
        return lines.assign(glacier=False)

    line_index, glacier_index = glaciers.sindex.query(lines.geometry, predicate="intersects")
    if len(line_index) == 0:
        return lines.assign(glacier=False)

    nearby = local_glaciers(line_index, glacier_index, glaciers.geometry.values)
    touching = nearby.index.to_numpy()
    untouched = lines.drop(index=touching).assign(glacier=False)
    crossing = lines.loc[touching]
    shapes = nearby.to_numpy()
    inside = crossing.assign(
        geometry=shapely.intersection(crossing.geometry.values, shapes), glacier=True
    )
    outside = crossing.assign(
        geometry=shapely.difference(crossing.geometry.values, shapes), glacier=False
    )

    parts = pd.concat([untouched, inside, outside], ignore_index=True).explode(index_parts=False)
    parts = parts[(parts.geometry.geom_type == "LineString") & ~parts.geometry.is_empty]
    return geopandas.GeoDataFrame(parts, crs=lines.crs)


def local_glaciers(line_index, glacier_index, shapes) -> pd.Series:
    pairs = pd.Series(shapes[glacier_index], index=line_index)
    return pairs.groupby(level=0).agg(lambda group: shapely.union_all(group.to_numpy()))


def as_frame(glaciers, crs) -> geopandas.GeoDataFrame:
    if isinstance(glaciers, BaseGeometry):
        frame = geopandas.GeoDataFrame(geometry=[glaciers], crs=crs)
        return frame.explode(index_parts=False).reset_index(drop=True)
    return glaciers
