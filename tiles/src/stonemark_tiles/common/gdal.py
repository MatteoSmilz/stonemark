import subprocess
import sys

from stonemark_tiles.common import progress


class GdalError(RuntimeError):
    """Un comando GDAL ha segnalato un errore."""


def run(args: list[str]) -> None:
    result = subprocess.run(
        args, check=False, stdout=progress.output(), stderr=subprocess.PIPE, text=True
    )
    if result.stderr:
        print(result.stderr, end="", file=progress.output() or sys.stderr)
    errors = [line for line in result.stderr.splitlines() if line.startswith("ERROR")]
    if result.returncode != 0 or errors:
        detail = (
            errors[0]
            if errors
            else f"codice di uscita {result.returncode}, comando: {' '.join(args)}"
        )
        raise GdalError(f"{args[0]}: {detail}")
