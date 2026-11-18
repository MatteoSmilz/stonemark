import os
import subprocess
from pathlib import Path

from stonemark_tiles.common import config
from stonemark_tiles.common.bounds import Bounds
from stonemark_tiles.osm import residential

JAVA_MEMORY = "-Xmx4g"


def install_profile() -> Path:
    subprocess.run(
        ["./gradlew", "--quiet", "installDist"],
        cwd=config.PROFILE_DIR,
        check=True,
    )
    return config.PROFILE_BIN


def build(name: str, bounds: Bounds, osm_file: Path) -> Path:
    output = config.BUILD_DIR / name / "osm.pmtiles"
    output.parent.mkdir(parents=True, exist_ok=True)
    profile = install_profile()
    residential_file = residential.build(name, bounds, osm_file)
    subprocess.run(
        [
            str(profile),
            f"--osm-path={osm_file}",
            f"--bounds={bounds}",
            f"--residential={residential_file}",
            f"--output={output}",
            "--output_layerstats=true",
            "--force",
        ],
        cwd=config.TILES_DIR,
        env={**os.environ, "JAVA_OPTS": JAVA_MEMORY},
        check=True,
    )
    return output
