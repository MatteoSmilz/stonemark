import resource
import time
from collections import deque
from contextlib import contextmanager
from datetime import datetime, timedelta
from pathlib import Path
from typing import IO

from rich.console import Console
from rich.progress import BarColumn, Progress, TaskID, TextColumn, TimeElapsedColumn

console = Console()

_log: IO[str] | None = None
_progress: Progress | None = None
_task: TaskID | None = None
_title = ""
_current: tuple[str, float] | None = None


def output() -> IO[str] | None:
    return _log


@contextmanager
def run(title: str, total: int, log_path: Path):
    global _log, _progress, _task, _title
    log_path.parent.mkdir(parents=True, exist_ok=True)
    start = time.monotonic()
    columns = (
        TextColumn("[bold]{task.description}"),
        BarColumn(),
        TextColumn("{task.percentage:>3.0f}%"),
        TimeElapsedColumn(),
    )
    with log_path.open("w") as log, Progress(*columns, console=console) as progress:
        _log, _progress, _title = log, progress, title
        _task = progress.add_task(title, total=total)
        try:
            yield
            _finish()
            summary = _summary(start)
            log.write(summary + "\n")
            console.print(f"[green]Fatto.[/] {summary}. Log completo in {log_path}")
        except BaseException:
            log.write(_summary(start) + "\n")
            log.flush()
            console.print(f"[red]Errore.[/] Ultime righe di {log_path}:")
            console.print(_tail(log_path, 30), markup=False, highlight=False)
            raise
        finally:
            _log = _progress = _task = None


def phase(description: str) -> None:
    global _current
    _finish()
    _current = (description, time.monotonic())
    if _progress is not None and _task is not None:
        _progress.update(_task, description=f"{_title} · {description}")
    else:
        console.print(f"{datetime.now():%H:%M:%S} {description}")


def note(message: str) -> None:
    """Un messaggio breve sopra la barra, senza cambiare fase."""
    console.print(f"{datetime.now():%H:%M:%S}   {message}", style="dim")


def _finish() -> None:
    global _current
    if _current is None:
        return
    description, start = _current
    elapsed = timedelta(seconds=round(time.monotonic() - start))
    console.print(f"{datetime.now():%H:%M:%S} [green]✓[/] {description:<35} [dim]({elapsed})[/]")
    if _log is not None:
        _log.write(f"{datetime.now():%H:%M:%S} ✓ {description} ({elapsed})\n")
        _log.flush()
    if _progress is not None and _task is not None:
        _progress.advance(_task)
    _current = None


def _tail(path: Path, lines: int) -> str:
    with path.open() as file:
        return "".join(deque(file, maxlen=lines))


def _summary(start: float) -> str:
    """Tempo totale e memoria massima usata, dal programma e dai programmi esterni che ha lanciato."""
    elapsed = timedelta(seconds=round(time.monotonic() - start))
    peak_kb = max(
        resource.getrusage(resource.RUSAGE_SELF).ru_maxrss,
        resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss,
    )
    return f"Tempo totale {elapsed}, memoria massima {peak_kb / 1024 / 1024:.1f} GB"
