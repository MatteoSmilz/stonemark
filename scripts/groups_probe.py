import json
import sys
import urllib.parse
import urllib.request
from pathlib import Path

SPARQL = "https://query.wikidata.org/sparql"
SEARCH = "https://www.wikidata.org/w/api.php"
USER_AGENT = "Stonemark/0.1 (https://github.com/matteosmilz/stonemark)"

GROUPS = ["Grigne", "Dolomiti di Brenta", "Gran Sasso d'Italia", "Monti Sibillini"]
CANDIDATES = 3
OUTPUT = Path(__file__).resolve().parent.parent / "tiles" / "build" / "groups-probe.geojson"


def get(url: str) -> dict:
    request = urllib.request.Request(
        url, headers={"User-Agent": USER_AGENT, "Accept": "application/json"}
    )
    with urllib.request.urlopen(request, timeout=120) as response:
        return json.load(response)


def search(name: str) -> list[dict]:
    params = {
        "action": "wbsearchentities",
        "search": name,
        "language": "it",
        "type": "item",
        "limit": CANDIDATES,
        "format": "json",
    }
    return get(f"{SEARCH}?{urllib.parse.urlencode(params)}")["search"]


def peaks(qid: str) -> list[dict]:
    query = f"""
        SELECT ?peak ?name ?coord ?ele WHERE {{
            ?peak wdt:P4552+ wd:{qid} ;
                  wdt:P625 ?coord .
            OPTIONAL {{ ?peak wdt:P2044 ?ele }}
            OPTIONAL {{ ?peak rdfs:label ?name FILTER(lang(?name) = "it") }}
        }}
    """
    rows = get(f"{SPARQL}?{urllib.parse.urlencode({'query': query, 'format': 'json'})}")["results"][
        "bindings"
    ]
    result = []
    for row in rows:
        lon, lat = row["coord"]["value"].removeprefix("Point(").removesuffix(")").split()
        result.append(
            {
                "id": row["peak"]["value"].rsplit("/", 1)[-1],
                "name": row.get("name", {}).get("value"),
                "ele": float(row["ele"]["value"]) if "ele" in row else None,
                "lon": float(lon),
                "lat": float(lat),
            }
        )
    return result


def main() -> None:
    features = []
    for name in GROUPS:
        print(f"\n{name}")
        for item in search(name):
            found = peaks(item["id"])
            elevations = [peak["ele"] for peak in found if peak["ele"] is not None]
            highest = f", la più alta {max(elevations):.0f} m" if elevations else ""
            print(
                f"  {item['id']} {item.get('label')} – {item.get('description', '')}: {len(found)} cime{highest}"
            )
            for peak in found:
                features.append(
                    {
                        "type": "Feature",
                        "geometry": {"type": "Point", "coordinates": [peak["lon"], peak["lat"]]},
                        "properties": {
                            "group": name,
                            "range": item["id"],
                            "name": peak["name"],
                            "ele": peak["ele"],
                        },
                    }
                )
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(
        json.dumps({"type": "FeatureCollection", "features": features}, ensure_ascii=False)
    )
    print(f"\n{len(features)} cime in {OUTPUT}")


if __name__ == "__main__":
    sys.exit(main())
