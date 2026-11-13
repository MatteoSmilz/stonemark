"""Generazione dei file PMTiles con Planetiler."""

import subprocess
from pathlib import Path

from stonemark_tiles import config
from stonemark_tiles.bounds import Bounds


def build_area(name: str, bounds: Bounds, jar: Path, osm_file: Path) -> Path:
    """Genera build/<name>.pmtiles con i dati OSM dentro il riquadro."""
    output = config.BUILD_DIR / f"{name}.pmtiles"
    output.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            "java",
            "-Xmx4g",
            "-jar",
            str(jar),
            f"--osm-path={osm_file}",
            f"--bounds={bounds}",
            "--download",
            f"--output={output}",
            "--force",
        ],
        cwd=config.TILES_DIR,
        check=True,
    )
    return output
