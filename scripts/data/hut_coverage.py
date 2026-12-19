import sys
from collections import Counter

import osmium
import osmium.filter

KINDS = {"alpine_hut": "rifugi", "wilderness_hut": "bivacchi"}
FIELDS = {
    "telefono": ("phone", "contact:phone", "contact:mobile"),
    "sito": ("website", "contact:website", "url"),
    "posti": ("capacity", "beds"),
    "gestore": ("operator",),
    "orari": ("opening_hours",),
    "quota": ("ele",),
}


class Huts(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.totals = Counter()
        self.found = Counter()

    def element(self, tags):
        kind = KINDS.get(tags.get("tourism"))
        if kind is None:
            return
        self.totals[kind] += 1
        for field, keys in FIELDS.items():
            if any(key in tags for key in keys):
                self.found[kind, field] += 1

    def node(self, node):
        self.element(node.tags)

    def way(self, way):
        self.element(way.tags)

    def relation(self, relation):
        self.element(relation.tags)


def main(path: str) -> None:
    huts = Huts()
    huts.apply_file(
        path,
        filters=[osmium.filter.TagFilter(("tourism", "alpine_hut"), ("tourism", "wilderness_hut"))],
    )
    for kind in KINDS.values():
        total = huts.totals[kind]
        print(f"{kind}: {total}")
        for field in FIELDS:
            count = huts.found[kind, field]
            print(f"  {field:<9} {count:>6}  {count / max(total, 1):6.1%}")


if __name__ == "__main__":
    main(sys.argv[1])
