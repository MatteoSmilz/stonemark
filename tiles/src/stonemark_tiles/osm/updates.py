import shutil
import subprocess
import sys
from pathlib import Path

from stonemark_tiles.common import download, progress
from stonemark_tiles.osm import extracts

BATCH_MB = 1000
UP_TO_DATE = 0
MORE_UPDATES = 1


def tool() -> str:
    local = Path(sys.executable).parent / "pyosmium-up-to-date"
    found = local if local.exists() else shutil.which("pyosmium-up-to-date")
    if found is None:
        raise SystemExit("pyosmium-up-to-date non trovato: uv add osmium")
    return str(found)


def update(path: Path) -> bool:
    before = path.stat().st_mtime
    while True:
        result = subprocess.run(
            [tool(), "-v", "--size", str(BATCH_MB), str(path)],
            stdout=progress.output(),
            stderr=subprocess.STDOUT,
            check=False,
        )
        if result.returncode == UP_TO_DATE:
            break
        if result.returncode != MORE_UPDATES:
            raise SystemExit(
                f"Aggiornamento di {path.name} non riuscito (codice {result.returncode})"
            )
    changed = path.stat().st_mtime != before
    progress.note(f"{path.name}: {'aggiornato' if changed else 'già aggiornato'}")
    return changed


def update_extract(name: str) -> None:
    composite = extracts.load().get(name)
    paths = (
        [download.fetch_geofabrik(source) for source in composite["sources"]]
        if composite
        else [download.fetch_osm(name)]
    )
    if any(update(path) for path in paths):
        progress.note("estratti aggiornati: la prossima generazione ricostruisce i dati OSM")
