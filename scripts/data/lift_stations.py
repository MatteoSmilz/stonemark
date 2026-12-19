import math
import sys
from collections import Counter, defaultdict

import osmium

LIFTS = {
    "cable_car": "cable_car",
    "gondola": "gondola",
    "mixed_lift": "gondola",
    "chair_lift": "chair_lift",
    "drag_lift": "drag_lift",
    "t-bar": "drag_lift",
    "j-bar": "drag_lift",
    "platter": "drag_lift",
    "rope_tow": "drag_lift",
}
KINDS = ("sul nodo", "entro 30 m", "entro 100 m", "nessuna")
CELL = 0.01
EXAMPLES = 15


def meters(a, b):
    lat = math.radians((a[1] + b[1]) / 2)
    dx = math.radians(b[0] - a[0]) * math.cos(lat)
    dy = math.radians(b[1] - a[1])
    return 6_371_000 * math.hypot(dx, dy)


def read(pbf):
    """Prima passata: impianti, stazioni e gli id dei nodi di cui servono le coordinate."""
    tags = [("aerialway", value) for value in [*LIFTS, "station"]]
    station_nodes = set()
    station_ways = []
    lifts = []
    for obj in osmium.FileProcessor(pbf).with_filter(osmium.filter.TagFilter(*tags)):
        value = obj.tags.get("aerialway")
        if obj.is_node() and value == "station":
            station_nodes.add(obj.id)
        elif obj.is_way():
            refs = [node.ref for node in obj.nodes]
            if len(refs) < 2:
                continue
            if value == "station":
                station_ways.append(refs)
            elif value in LIFTS:
                lifts.append((obj.id, LIFTS[value], refs[0], refs[-1]))
    return station_nodes, station_ways, lifts


def locations(pbf, ids):
    found = {}
    processor = osmium.FileProcessor(pbf, osmium.osm.NODE).with_filter(osmium.filter.IdFilter(ids))
    for node in processor:
        found[node.id] = (node.location.lon, node.location.lat)
    return found


def main(pbf):
    station_nodes, station_ways, lifts = read(pbf)
    on_station = station_nodes | {ref for refs in station_ways for ref in refs}
    needed = on_station | {ref for lift in lifts for ref in lift[2:]}
    coords = locations(pbf, needed)

    grid = defaultdict(list)
    for ref in on_station:
        if ref in coords:
            lon, lat = coords[ref]
            grid[(int(lon // CELL), int(lat // CELL))].append((lon, lat))

    def nearest(point):
        cx, cy = int(point[0] // CELL), int(point[1] // CELL)
        best = math.inf
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                for station in grid.get((cx + dx, cy + dy), ()):
                    best = min(best, meters(point, station))
        return best

    def kind(ref):
        if ref in on_station:
            return "sul nodo"
        distance = nearest(coords[ref]) if ref in coords else math.inf
        if distance <= 30:
            return "entro 30 m"
        if distance <= 100:
            return "entro 100 m"
        return "nessuna"

    ends = defaultdict(Counter)
    both_missing = Counter()
    examples = []
    for way_id, lift_class, first, last in lifts:
        kinds = (kind(first), kind(last))
        for k in kinds:
            ends[lift_class][k] += 1
        if kinds == ("nessuna", "nessuna"):
            both_missing[lift_class] += 1
        if "nessuna" in kinds and len(examples) < EXAMPLES:
            examples.append(way_id)

    print(
        f"{len(lifts)} impianti, {len(station_nodes)} stazioni come nodo, {len(station_ways)} come area\n"
    )
    print(f"{'estremi':<12}" + "".join(f"{k:>14}" for k in KINDS) + f"{'senza nessuna':>16}")
    totals = Counter()
    for lift_class, counter in sorted(ends.items()):
        totals.update(counter)
        row = "".join(f"{counter[k]:>14}" for k in KINDS)
        print(f"{lift_class:<12}{row}{both_missing[lift_class]:>16}")
    row = "".join(f"{totals[k]:>14}" for k in KINDS)
    print(f"{'totale':<12}{row}{sum(both_missing.values()):>16}")
    missing = totals["nessuna"]
    print(
        f"\n{missing} estremi su {sum(totals.values())} senza stazione ({missing / max(sum(totals.values()), 1):.0%})"
    )
    print("\nEsempi da guardare:")
    for way_id in examples:
        print(f"  https://www.openstreetmap.org/way/{way_id}")


if __name__ == "__main__":
    main(sys.argv[1])
