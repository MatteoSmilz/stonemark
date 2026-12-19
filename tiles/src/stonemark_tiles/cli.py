import argparse

from stonemark_tiles.common import areas, config, download, progress, regions
from stonemark_tiles.osm import catalog, profile, stats, updates
from stonemark_tiles.search import build as search_build
from stonemark_tiles.terrain import contours, dem, elevation, hillshade

AREA_PHASES = 3 + profile.PHASES + contours.PHASES


def run_areas(args: argparse.Namespace) -> None:
    print("Aree di prova:")
    for area in areas.load().values():
        print(f"  {area.name:16} {area.osm:11} {area.description}")
    print("Regioni:")
    for name, values in regions.load().items():
        print(f"  {name:16} {values['osm']:11} {values['name']}")


def run_fetch(args: argparse.Namespace) -> None:
    download.fetch_pmtiles()
    download.fetch_osm(args.area.osm)


def run_dem(args: argparse.Namespace) -> None:
    output = dem.prepare(args.area.name, args.area.bounds)
    print(f"Creato {output}")


def run_hillshade(args: argparse.Namespace) -> None:
    pmtiles_bin = download.fetch_pmtiles()
    output = hillshade.build(args.area.name, args.area.bounds, pmtiles_bin)
    print(f"Creato {output}")


def run_elevation(args: argparse.Namespace) -> None:
    pmtiles_bin = download.fetch_pmtiles()
    output = elevation.build(args.area.name, args.area.bounds, pmtiles_bin)
    print(f"Creato {output}")


def run_contours(args: argparse.Namespace) -> None:
    osm_file = download.fetch_osm(args.area.osm)
    output = contours.build(args.area.name, args.area.bounds, osm_file)
    print(f"Creato {output}")


def run_osm(args: argparse.Namespace) -> None:
    osm_file = download.fetch_osm(args.area.osm)
    water_polygons = download.fetch_water_polygons()
    output = profile.build(args.area.name, args.area.bounds, osm_file, water_polygons)
    print(f"Creato {output}")


def run_area(args: argparse.Namespace) -> None:
    area = args.area
    log_path = config.BUILD_DIR / area.name / "generate.log"
    with progress.run(area.name, total=AREA_PHASES, log_path=log_path):
        progress.phase("download dei dati")
        pmtiles_bin = download.fetch_pmtiles()
        osm_file = download.fetch_osm(area.osm)
        water_polygons = download.fetch_water_polygons()
        profile.build(area.name, area.bounds, osm_file, water_polygons)
        progress.phase("ricerca")
        search_build.build(area.name)
        progress.phase("ombreggiatura")
        hillshade.build(area.name, area.bounds, pmtiles_bin)
        contours.build(area.name, area.bounds, osm_file)


def run_stats(args: argparse.Namespace) -> None:
    path = config.BUILD_DIR / args.area.name / "osm.pmtiles.layerstats.tsv.gz"
    stats_table = stats.load(path)
    print("Layer più pesante per zoom (KB, non compresso):")
    print(stats.max_kb_by_layer(stats_table).to_string())
    print()
    print("Tassello più pesante per zoom (KB, compresso):")
    print(stats.max_kb_by_zoom(stats_table).to_string())


def add_area_arguments(parser: argparse.ArgumentParser) -> None:
    parser.add_argument(
        "area", type=areas.get, help="nome dell'area (areas.toml) o della regione (regions.toml)"
    )


def run_publish(args: argparse.Namespace) -> None:
    output = catalog.publish(args.area.name)
    print(f"Creato {output}")


def run_search(args: argparse.Namespace) -> None:
    for output in search_build.build(args.area.name):
        print(f"Creato {output}")


def run_update_osm(args: argparse.Namespace) -> None:
    updates.update_extract(args.area.osm)


def main() -> None:
    parser = argparse.ArgumentParser(
        prog="stonemark-tiles",
        description="Genera le mappe dell'app Stonemark.",
    )
    commands = parser.add_subparsers(dest="command", required=True)

    listing = commands.add_parser("areas", help="elenca le aree di test")
    listing.set_defaults(handler=run_areas)

    area_commands = [
        ("fetch", "scarica i dati e gli strumenti di un'area", run_fetch),
        ("dem", "prepara il modello del terreno di un'area", run_dem),
        ("hillshade", "genera l'ombreggiatura di un'area", run_hillshade),
        ("elevation", "genera i tasselli del terreno (quote) di un'area", run_elevation),
        ("contours", "genera le curve di livello di un'area", run_contours),
        ("osm", "genera i dati OSM di un'area con il profilo Stonemark", run_osm),
        ("area", "genera tutti i file di un'area", run_area),
        ("stats", "statistiche dei tasselli di osm.pmtiles di un'area", run_stats),
        ("publish", "prepara la cartella da pubblicare (catalogo e file) di un'area", run_publish),
        ("search", "indici di ricerca per nome dell'area, uno per zona", run_search),
        (
            "update-osm",
            "aggiorna gli estratti OSM di un'area con le modifiche giornaliere",
            run_update_osm,
        ),
    ]
    for name, help_text, handler in area_commands:
        command = commands.add_parser(name, help=help_text)
        add_area_arguments(command)
        command.set_defaults(handler=handler)

    args = parser.parse_args()
    args.handler(args)
