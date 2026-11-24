import re
from pathlib import Path

import geopandas
import pandas
from shapely.geometry import MultiPolygon

from stonemark_tiles.common import gdal


def extract(osm_file: Path, iso: str | list[str], output: Path) -> Path:
    """Il confine della regione, o l'unione delle regioni, con questi codici ISO 3166-2."""
    codes = [iso] if isinstance(iso, str) else iso
    matches = " OR ".join(iso_condition(code) for code in codes)
    output.unlink(missing_ok=True)
    output.parent.mkdir(parents=True, exist_ok=True)
    gdal.run(
        [
            "ogr2ogr",
            "-f",
            "GPKG",
            "-where",
            f"boundary = 'administrative' AND ({matches})",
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


def iso_condition(code: str) -> str:
    """Il filtro GDAL per un codice ISO: regioni ("IT-23", ISO 3166-2) o stati ("SM", ISO 3166-1)."""
    key = "ISO3166-2" if "-" in code else "ISO3166-1"
    return f'other_tags LIKE \'%"{key}"=>"{code}"%\''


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


ISO_TAG = re.compile(r'"ISO3166-[12]"=>"([^"]+)"')


def iso_codes(boundaries: geopandas.GeoDataFrame) -> pandas.Series:
    """Il codice ISO di ogni forma (regione o stato), letto dai tag OSM in other_tags."""
    return boundaries["other_tags"].str.extract(ISO_TAG, expand=False)
