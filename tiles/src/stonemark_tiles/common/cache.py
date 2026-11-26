from collections.abc import Callable, Iterator, Sequence
from contextlib import contextmanager
from pathlib import Path

from stonemark_tiles.common import config, progress

AREA_DEFINITIONS = (config.TILES_DIR / "areas.toml",)


def is_fresh(output: Path, *inputs: Path) -> bool:
    if not output.exists():
        return False
    dependencies = [path for path in (*inputs, *AREA_DEFINITIONS) if path.exists()]
    newest = max(path.stat().st_mtime for path in dependencies)
    fresh = output.stat().st_mtime > newest
    if fresh:
        progress.note(f"riuso {output.name}: dati e codice invariati")
    return fresh


@contextmanager
def completed(output: Path) -> Iterator[Path]:
    temporary = output.with_name(f"{output.stem}.tmp{output.suffix}")
    temporary.unlink(missing_ok=True)
    yield temporary
    temporary.replace(output)


def produce(output: Path, inputs: Sequence[Path], make: Callable[[Path], object]) -> Path:
    if is_fresh(output, *inputs):
        return output
    with completed(output) as temporary:
        make(temporary)
    return output
