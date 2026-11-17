from pathlib import Path

import geopandas
import pandas as pd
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


def union(glaciers_file: Path, crs) -> BaseGeometry:
    glaciers = geopandas.read_file(glaciers_file)
    if glaciers.empty:
        return GeometryCollection()
    return glaciers.to_crs(crs).union_all()


def split(lines: geopandas.GeoDataFrame, glaciers: BaseGeometry) -> geopandas.GeoDataFrame:
    if glaciers.is_empty:
        return lines.assign(glacier=False)

    touching = lines.sindex.query(glaciers, predicate="intersects")
    untouched = lines.drop(lines.index[touching]).assign(glacier=False)
    crossing = lines.iloc[touching]
    inside = crossing.assign(geometry=crossing.geometry.intersection(glaciers), glacier=True)
    outside = crossing.assign(geometry=crossing.geometry.difference(glaciers), glacier=False)

    parts = pd.concat([untouched, inside, outside], ignore_index=True).explode(index_parts=False)
    parts = parts[(parts.geometry.geom_type == "LineString") & ~parts.geometry.is_empty]
    return geopandas.GeoDataFrame(parts, crs=lines.crs)
