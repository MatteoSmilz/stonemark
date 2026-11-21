from pathlib import Path

import geopandas
from shapely.geometry import MultiPolygon

from stonemark_tiles.common import gdal


def extract(osm_file: Path, iso: str, output: Path) -> Path:
    output.unlink(missing_ok=True)
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "GPKG",
            "-where",
            f"boundary = 'administrative' AND other_tags LIKE '%\"ISO3166-2\"=>\"{iso}\"%'",
            "-nln",
            "boundary",
            str(output),
            str(osm_file),
            "multipolygons",
        ]
    )
    if geopandas.read_file(output).empty:
        raise SystemExit(f"Nessun confine con codice {iso} nell'estratto {osm_file.name}")
    return output


def write_poly(boundary: Path, output: Path, name: str) -> Path:
    shape = geopandas.read_file(boundary).geometry.union_all()
    polygons = shape.geoms if isinstance(shape, MultiPolygon) else [shape]
    lines = [name]
    section = 1
    for polygon in polygons:
        lines += ring_section(str(section), polygon.exterior.coords)
        section += 1
        for hole in polygon.interiors:
            lines += ring_section(f"!{section}", hole.coords)
            section += 1
    lines.append("END")
    output.write_text("\n".join(lines) + "\n")
    return output


def ring_section(label: str, coords) -> list[str]:
    return [label, *(f"   {x:.7f}   {y:.7f}" for x, y in coords), "END"]
