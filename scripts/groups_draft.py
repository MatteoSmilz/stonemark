import hashlib
import json
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import defaultdict
from pathlib import Path

from pyproj import Transformer
from shapely.geometry import MultiPoint

SPARQL = "https://query.wikidata.org/sparql"
USER_AGENT = "Stonemark/0.1 (https://github.com/matteosmilz/stonemark)"
OUTPUT = Path(__file__).resolve().parent.parent / "tiles" / "groups.draft.toml"
MIN_PEAKS = 10
MAX_AREA_KM2 = 5_000
BATCH = 200
TO_METERS = Transformer.from_crs("EPSG:4326", "EPSG:3035", always_xy=True)
CACHE = Path(__file__).resolve().parent.parent / "tiles" / "build" / "groups-draft"
ATTEMPTS = 3


def area_km2(points: dict[str, tuple[float, float]]) -> float:
    hull = MultiPoint([TO_METERS.transform(lon, lat) for lon, lat in points.values()]).convex_hull
    return hull.area / 1_000_000


def query(text: str) -> list[dict]:
    path = CACHE / f"{hashlib.sha256(text.encode()).hexdigest()[:16]}.json"
    if path.exists():
        return json.loads(path.read_text())
    data = urllib.parse.urlencode({"query": text, "format": "json"}).encode()
    request = urllib.request.Request(
        SPARQL, data=data, headers={"User-Agent": USER_AGENT, "Accept": "application/json"}
    )
    for attempt in range(1, ATTEMPTS + 1):
        try:
            with urllib.request.urlopen(request, timeout=300) as response:
                rows = json.load(response)["results"]["bindings"]
            CACHE.mkdir(parents=True, exist_ok=True)
            path.write_text(json.dumps(rows))
            return rows
        except (json.JSONDecodeError, urllib.error.URLError, TimeoutError) as error:
            if attempt == ATTEMPTS:
                raise
            print(f"Wikidata: risposta non valida ({error}), riprovo tra {30 * attempt} s")
            time.sleep(30 * attempt)
    raise AssertionError("non raggiungibile")


def qid(row: dict, key: str) -> str:
    return row[key]["value"].rsplit("/", 1)[-1]


def peaks_by_range() -> dict[str, dict[str, tuple[float, float]]]:
    rows = query("""
        SELECT ?peak ?range ?coord WHERE {
            VALUES ?type { wd:Q8502 wd:Q207326 wd:Q54050 }
            ?peak wdt:P31 ?type ;
                  wdt:P17 wd:Q38 ;
                  wdt:P4552 ?range ;
                  wdt:P625 ?coord .
        }
    """)
    result: dict[str, dict[str, tuple[float, float]]] = defaultdict(dict)
    for row in rows:
        value = row["coord"]["value"]
        if not value.startswith("Point("):
            continue
        lon, lat = value.removeprefix("Point(").removesuffix(")").split()
        result[qid(row, "range")][qid(row, "peak")] = (float(lon), float(lat))
    return result


def ranges_info(ids: set[str]) -> dict[str, dict]:
    info: dict[str, dict] = {}
    pending = list(ids)
    while pending:
        batch, pending = pending[:BATCH], pending[BATCH:]
        values = " ".join(f"wd:{item}" for item in batch)
        rows = query(f"""
            SELECT ?range ?name ?parent WHERE {{
                VALUES ?range {{ {values} }}
                OPTIONAL {{ ?range wdt:P4552 ?parent }}
                SERVICE wikibase:label {{ bd:serviceParam wikibase:language "it,en". ?range rdfs:label ?name. }}
            }}
        """)
        for row in rows:
            item = info.setdefault(
                qid(row, "range"), {"name": row["name"]["value"], "parents": set()}
            )
            if "parent" in row:
                item["parents"].add(qid(row, "parent"))
        pending += [
            parent
            for row in rows
            if "parent" in row
            for parent in [qid(row, "parent")]
            if parent not in info and parent not in pending
        ]
    return info


def main() -> None:
    direct = peaks_by_range()
    info = ranges_info(set(direct))

    def ancestors(item: str) -> set[str]:
        seen, stack = set(), list(info.get(item, {}).get("parents", ()))
        while stack:
            parent = stack.pop()
            if parent not in seen:
                seen.add(parent)
                stack += info.get(parent, {}).get("parents", ())
        return seen

    total: dict[str, dict[str, tuple[float, float]]] = defaultdict(dict)
    for item, peaks in direct.items():
        for target in {item, *ancestors(item)}:
            total[target].update(peaks)

    areas = {item: area_km2(peaks) for item, peaks in total.items() if len(peaks) >= MIN_PEAKS}
    chosen = {item for item, area in areas.items() if area <= MAX_AREA_KM2 and item in info}

    duplicates: dict[str, str] = {}
    by_peaks: dict[frozenset[str], list[str]] = defaultdict(list)
    for item in chosen:
        by_peaks[frozenset(total[item])].append(item)
    for same in by_peaks.values():
        if len(same) < 2:
            continue
        deepest = [
            item
            for item in same
            if not any(item in ancestors(other) for other in same if other != item)
        ]
        keep = min(deepest)
        for item in same:
            if item != keep:
                chosen.discard(item)
                if item not in ancestors(keep):
                    duplicates[keep] = item

    conflicts: dict[str, list[tuple[str, int]]] = defaultdict(list)
    ordered = sorted(chosen)
    for index, first in enumerate(ordered):
        for second in ordered[index + 1 :]:
            if first in ancestors(second) or second in ancestors(first):
                continue
            shared = len(total[first].keys() & total[second].keys())
            if shared:
                conflicts[first].append((second, shared))
                conflicts[second].append((first, shared))

    def nearest_chosen_parent(item: str) -> str | None:
        level = set(info[item]["parents"])
        seen: set[str] = set()
        while level:
            found = sorted(level & chosen)
            if found:
                return found[0]
            seen |= level
            level = {
                parent for item in level for parent in info.get(item, {}).get("parents", ())
            } - seen
        return None

    lines = [
        "# Bozza da rivedere: tieni le catene che hanno senso come zona, poi copia le voci in groups.toml.",
        "",
    ]
    for item in sorted(chosen, key=lambda it: (-areas[it], info[it]["name"])):
        parent = nearest_chosen_parent(item)
        lines += [
            f"[{item.lower()}]  # {areas[item]:,.0f} km², {len(total[item])} cime",
            f'name = "{info[item]["name"]}"',
            f'wikidata = "{item}"',
        ]
        if item in duplicates:
            other = duplicates[item]
            lines.append(
                f"# stesse cime di {other} ({info[other]['name']}): uno dei due è un doppione in Wikidata"
            )
        for other, shared in sorted(conflicts.get(item, []), key=lambda it: -it[1]):
            lines.append(
                f"# CONFLITTO: {shared} cime in comune con {other.lower()} ({info[other]['name']})"
            )
        if parent:
            lines.append(f'parent = "{parent.lower()}"  # {info[parent]["name"]}')
        lines.append("")
    OUTPUT.write_text("\n".join(lines))
    print(f"{len(chosen)} catene in {OUTPUT}")


if __name__ == "__main__":
    main()
