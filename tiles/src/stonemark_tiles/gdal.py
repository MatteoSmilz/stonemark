import subprocess
import sys


class GdalError(RuntimeError):
    """Un comando GDAL ha segnalato un errore."""


def run(args: list[str]) -> None:
    result = subprocess.run(args, check=False, stderr=subprocess.PIPE, text=True)
    if result.stderr:
        print(result.stderr, end="", file=sys.stderr)
    errors = [line for line in result.stderr.splitlines() if line.startswith("ERROR")]
    if result.returncode != 0 or errors:
        detail = errors[0] if errors else f"codice di uscita {result.returncode}"
        raise GdalError(f"{args[0]}: {detail}")
