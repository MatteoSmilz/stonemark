import argparse

from stonemark_tiles.common import download
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.osm import profile
from stonemark_tiles.terrain import contours, dem, hillshade


def run_fetch() -> None:
    download.fetch_osm()


def run_dem(args: argparse.Namespace) -> None:
    output = dem.prepare(args.name, args.bounds)
    print(f"Creato {output}")


def add_area_arguments(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("name", help="nome dell'area, es. gran-paradiso")
    parser.add_argument("bounds", type=Bounds.parse, help="riquadro ovest,sud,est,nord")


def run_hillshade(args: argparse.Namespace) -> None:
    pmtiles_bin = download.fetch_pmtiles()
    output = hillshade.build(args.name, args.bounds, pmtiles_bin)
    print(f"Creato {output}")


def run_contours(args: argparse.Namespace) -> None:
    osm_file = download.fetch_osm()
    output = contours.build(args.name, args.bounds, osm_file)
    print(f"Creato {output}")


def run_osm(args: argparse.Namespace) -> None:
    osm_file = download.fetch_osm()
    output = profile.build(args.name, args.bounds, osm_file)
    print(f"Creato {output}")


def run_area(args: argparse.Namespace) -> None:
    run_osm(args)
    run_hillshade(args)
    run_contours(args)


def main() -> None:
    parser = argparse.ArgumentParser(
        prog="stonemark-tiles",
        description="Genera le mappe dell'app Stonemark.",
    )
    commands = parser.add_subparsers(dest="command", required=True)

    fetch = commands.add_parser("fetch", help="scarica l'estratto OSM")
    fetch.set_defaults(handler=run_fetch)

    terrain = commands.add_parser("dem", help="prepara il modello del terreno di un riquadro")
    add_area_arguments(terrain)
    terrain.set_defaults(handler=run_dem)

    shade = commands.add_parser("hillshade", help="genera l'ombreggiatura di un riquadro")
    add_area_arguments(shade)
    shade.set_defaults(handler=run_hillshade)

    lines = commands.add_parser("contours", help="genera le curve di livello di un riquadro")
    add_area_arguments(lines)
    lines.set_defaults(handler=run_contours)

    profile = commands.add_parser("osm", help="genera i dati OSM con il profilo di Stonemark")
    add_area_arguments(profile)
    profile.set_defaults(handler=run_osm)

    area = commands.add_parser("area", help="genera tutti i file di un'area")
    add_area_arguments(area)
    area.set_defaults(handler=run_area)

    args = parser.parse_args()
    args.handler(args)
