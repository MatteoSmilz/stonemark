import subprocess
import tomllib
from pathlib import Path

import geopandas

from stonemark_tiles.common import boundaries, cache, config, download, progress

EXTRACTS_FILE = config.TILES_DIR / "extracts.toml"
METRIC_CRS = "EPSG:32632"


def load() -> dict:
    with EXTRACTS_FILE.open("rb") as file:
        return tomllib.load(file)


def build(name: str) -> Path:
    values = load()[name]
    work_dir = config.DATA_DIR / "extracts"
    output = work_dir / f"{name}.osm.pbf"
    sources = [download.fetch_geofabrik(path) for path in values["sources"]]
    if cache.is_fresh(output, EXTRACTS_FILE, Path(__file__), *sources):
        return output
    work_dir.mkdir(parents=True, exist_ok=True)
    progress.note(f"estratto {name}: confine di ritaglio")
    clip = clip_polygon(name, sources[0], values["clip_iso"], values.get("margin_km", 0), work_dir)
    progress.note(f"estratto {name}: unione di {len(sources)} estratti")
    merged = work_dir / f"{name}-merged.osm.pbf"
    osmium(["merge", *map(str, sources), "-o", str(merged), "--overwrite"])
    progress.note(f"estratto {name}: versioni più recenti")
    latest = work_dir / f"{name}-latest.osm.pbf"
    osmium(["time-filter", str(merged), "-o", str(latest), "--overwrite"])
    merged.unlink()
    progress.note(f"estratto {name}: ritaglio")
    with cache.completed(output) as temporary:
        osmium(
            [
                "extract",
                "-p",
                str(clip),
                "--strategy",
                "smart",
                str(latest),
                "-o",
                str(temporary),
                "-f",
                "pbf",
                "--overwrite",
            ]
        )
    latest.unlink()
    return output


def clip_polygon(
    name: str, osm_file: Path, codes: list[str], margin_km: float, work_dir: Path
) -> Path:
    boundary = boundaries.extract(osm_file, codes, work_dir / f"{name}-boundary.gpkg")
    shape = geopandas.read_file(boundary).to_crs(METRIC_CRS)
    clipped = geopandas.GeoDataFrame(
        geometry=[shape.union_all().buffer(margin_km * 1000)], crs=METRIC_CRS
    ).to_crs("EPSG:4326")
    clip_gpkg = work_dir / f"{name}-clip.gpkg"
    clip_gpkg.unlink(missing_ok=True)
    clipped.to_file(clip_gpkg, driver="GPKG")
    return boundaries.write_poly(clip_gpkg, work_dir / f"{name}-clip.poly", name)


def osmium(args: list[str]) -> None:
    subprocess.run(
        ["osmium", *args, "--no-progress"],
        check=True,
        stdout=progress.output(),
        stderr=subprocess.STDOUT,
    )
