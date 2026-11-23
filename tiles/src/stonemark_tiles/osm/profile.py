import os
import subprocess
from pathlib import Path

from stonemark_tiles.common import cache, config, progress
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.osm import built_areas, hard_terrain

JAVA_MEMORY = "-Xmx12g"
PHASES = 4


def install_profile() -> Path:
    sources = [
        *config.PROFILE_DIR.joinpath("src").rglob("*"),
        *config.PROFILE_DIR.glob("*.gradle.kts"),
    ]
    if cache.is_fresh(config.PROFILE_BIN, *sources):
        return config.PROFILE_BIN
    subprocess.run(
        ["./gradlew", "--quiet", "installDist"],
        cwd=config.PROFILE_DIR,
        check=True,
        stdout=progress.output(),
        stderr=subprocess.STDOUT,
    )
    config.PROFILE_BIN.touch()
    return config.PROFILE_BIN


def build(name: str, bounds: Bounds, osm_file: Path, water_polygons: Path) -> Path:
    output = config.BUILD_DIR / name / "osm.pmtiles"
    output.parent.mkdir(parents=True, exist_ok=True)
    progress.phase("OSM: compilazione del profilo")
    profile = install_profile()
    built_areas_file = built_areas.build(name, bounds, osm_file)
    hard_terrain_file = hard_terrain.build(name, bounds, osm_file)
    progress.phase("OSM: aree costruite")
    built_areas_file = built_areas.build(name, bounds, osm_file)
    progress.phase("OSM: terreno difficile")
    hard_terrain_file = hard_terrain.build(name, bounds, osm_file)
    progress.phase("OSM: Planetiler")
    subprocess.run(
        [
            str(profile),
            f"--osm-path={osm_file}",
            f"--water-polygons-path={water_polygons}",
            f"--bounds={bounds}",
            *polygon_argument(name),
            f"--built-areas={built_areas_file}",
            f"--hard-terrain={hard_terrain_file}",
            f"--output={output}",
            "--output_layerstats=true",
            "--force",
        ],
        cwd=config.TILES_DIR,
        env={**os.environ, "JAVA_OPTS": JAVA_MEMORY},
        check=True,
        stdout=progress.output(),
        stderr=subprocess.STDOUT,
    )
    return output


def polygon_argument(name: str) -> list[str]:
    polygon = config.BUILD_DIR / name / "boundary.poly"
    return [f"--polygon={polygon}"] if polygon.exists() else []
