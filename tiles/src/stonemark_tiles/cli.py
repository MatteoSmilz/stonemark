"""Comandi da terminale della pipeline cartografica."""

import argparse

from stonemark_tiles import download, planetiler
from stonemark_tiles.bounds import Bounds


def main() -> None:
    parser = argparse.ArgumentParser(
        prog="stonemark-tiles",
        description="Genera le mappe dell'app Stonemark.",
    )
    commands = parser.add_subparsers(dest="command", required=True)

    commands.add_parser("fetch", help="scarica Planetiler e l'estratto OSM")

    build = commands.add_parser("build-area", help="genera il PMTiles di un riquadro")
    build.add_argument("name", help="nome del file da generare, es. gran-paradiso")
    build.add_argument("bounds", type=Bounds.parse, help="riquadro ovest,sud,est,nord")

    args = parser.parse_args()

    jar = download.fetch_planetiler()
    osm_file = download.fetch_osm()

    if args.command == "build-area":
        output = planetiler.build_area(args.name, args.bounds, jar, osm_file)
        print(f"Creato {output}")
