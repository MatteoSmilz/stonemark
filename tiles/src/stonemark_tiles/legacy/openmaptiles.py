import subprocess
from pathlib import Path

from stonemark_tiles.common import config
from stonemark_tiles.common.bounds import Bounds


def build_area(name: str, bounds: Bounds, jar: Path, osm_file: Path) -> Path:
    output = config.BUILD_DIR / name / "base.pmtiles"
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
            "--transportation-z13-paths=true",
            f"--output={output}",
            "--force",
        ],
        cwd=config.TILES_DIR,
        check=True,
    )
    return output
