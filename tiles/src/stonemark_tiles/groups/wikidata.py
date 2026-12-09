import json
import logging
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from pathlib import Path

SPARQL = "https://query.wikidata.org/sparql"
USER_AGENT = "Stonemark/0.1 (https://github.com/matteosmilz/stonemark)"
TIMEOUT_SECONDS = 120
ATTEMPTS = 4
RETRY_SECONDS = 20
PAUSE_SECONDS = 1

log = logging.getLogger(__name__)


@dataclass(frozen=True)
class Peak:
    id: str
    name: str | None
    lon: float
    lat: float
    ele: float | None


def fetch(qid: str) -> list[Peak]:
    query = f"""
        SELECT ?peak ?name ?coord ?ele WHERE {{
            ?peak wdt:P4552+ wd:{qid} ;
                  wdt:P625 ?coord .
            VALUES ?type {{ wd:Q8502 wd:Q207326 wd:Q54050 }}
            ?peak wdt:P31 ?type .
            OPTIONAL {{ ?peak wdt:P2044 ?ele }}
            OPTIONAL {{ ?peak rdfs:label ?name FILTER(lang(?name) = "it") }}
        }}
    """
    data = urllib.parse.urlencode({"query": query, "format": "json"}).encode()
    request = urllib.request.Request(
        SPARQL, data=data, headers={"User-Agent": USER_AGENT, "Accept": "application/json"}
    )
    for attempt in range(1, ATTEMPTS + 1):
        try:
            with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
                rows = json.load(response)["results"]["bindings"]
            break
        except (json.JSONDecodeError, urllib.error.URLError, TimeoutError) as error:
            if attempt == ATTEMPTS:
                raise
            log.warning(
                "Wikidata: %s per %s, riprovo tra %d s", error, qid, RETRY_SECONDS * attempt
            )
            time.sleep(RETRY_SECONDS * attempt)
    time.sleep(PAUSE_SECONDS)

    peaks = {}
    for row in rows:
        position = _point(row["coord"]["value"])
        if position is None:
            continue
        peak_id = row["peak"]["value"].rsplit("/", 1)[-1]
        peaks[peak_id] = Peak(
            id=peak_id,
            name=row.get("name", {}).get("value"),
            lon=position[0],
            lat=position[1],
            ele=_number(row["ele"]["value"]) if "ele" in row else None,
        )
    return list(peaks.values())


def cached(qid: str, cache_dir: Path) -> list[Peak]:
    path = cache_dir / f"{qid}.json"
    if path.exists():
        return [Peak(**peak) for peak in json.loads(path.read_text())]
    log.info("Wikidata: cime di %s", qid)
    peaks = fetch(qid)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps([peak.__dict__ for peak in peaks], ensure_ascii=False))
    return peaks


def _number(value: str) -> float | None:
    try:
        return float(value)
    except ValueError:
        return None


def _point(value: str) -> tuple[float, float] | None:
    if not value.startswith("Point("):
        return None
    try:
        lon, lat = value.removeprefix("Point(").removesuffix(")").split()
        return float(lon), float(lat)
    except ValueError:
        return None
