from __future__ import annotations

import fnmatch
import re
import subprocess
import sys
import tomllib
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONFIG = Path(__file__).with_name("file_lengths.toml")
RUST_TESTS = re.compile(r"^#\[cfg\(test\)\]\s*\n(pub(\(crate\))?\s+)?mod tests\b", re.MULTILINE)


@dataclass(frozen=True)
class Length:
    code: int
    tests: int = 0


def tracked_files() -> list[str]:
    result = subprocess.run(
        ["git", "ls-files"], cwd=ROOT, capture_output=True, text=True, check=True
    )
    return result.stdout.splitlines()


def language_of(path: str, languages: dict[str, list[str]]) -> str | None:
    name = Path(path).name
    for language, patterns in languages.items():
        if any(fnmatch.fnmatch(name, pattern) for pattern in patterns):
            return language
    return None


def measure(path: str, language: str) -> Length:
    text = (ROOT / path).read_text(encoding="utf-8")
    lines = text.count("\n")
    if language != "rust":
        return Length(lines)
    if "tests" in Path(path).parts[:-1] or Path(path).name == "tests.rs":
        return Length(0, lines)
    found = RUST_TESTS.search(text)
    if found is None:
        return Length(lines)
    code = text.count("\n", 0, found.start())
    return Length(code, lines - code)


def problems(config: dict) -> list[str]:
    limits = config["limits"]
    exceptions = config.get("exceptions", {})
    files = tracked_files()
    found = []
    for path in files:
        language = language_of(path, config["languages"])
        if language is None or not (ROOT / path).is_file():
            continue
        length = measure(path, language)
        exception = exceptions.get(path, {})
        code_limit = exception.get("limit", limits[language])
        tests_limit = exception.get("tests", limits["rust_tests"])
        if length.code > code_limit:
            found.append(f"{path}: {length.code} righe, limite {code_limit}")
        if length.tests > tests_limit:
            found.append(f"{path}: {length.tests} righe di test, limite {tests_limit}")
        if exception and length.code <= limits[language] and length.tests <= limits["rust_tests"]:
            found.append(f"{path}: rientra nel limite, togli la sua eccezione")
        if exception and not exception.get("reason"):
            found.append(f"{path}: eccezione senza motivo")
    for path in exceptions:
        if path not in files:
            found.append(f"{path}: eccezione per un file che non c'è più")
    return found


def main() -> int:
    config = tomllib.loads(CONFIG.read_text(encoding="utf-8"))
    found = problems(config)
    for problem in found:
        print(problem)
    if found:
        print(f"\nLimiti ed eccezioni: {CONFIG.relative_to(ROOT)}")
        return 1
    print("Lunghezze dei file: tutto nei limiti")
    return 0


if __name__ == "__main__":
    sys.exit(main())
