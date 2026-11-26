import pandas
from shapely.geometry import box

from stonemark_tiles.common.zones import Zone
from stonemark_tiles.search.build import assign


def test_features_on_the_border_belong_to_both_zones():
    features = pandas.DataFrame(
        {
            "osm_type": ["n", "n", "n"],
            "osm_id": [1, 2, 3],
            "lon": [7.0, 7.5, 9.0],
            "lat": [45.5, 45.5, 45.5],
        }
    )
    zones = [
        Zone("ovest", "Ovest", box(6.5, 45.0, 7.0, 46.0)),
        Zone("est", "Est", box(7.0, 45.0, 8.0, 46.0)),
    ]

    assigned = assign(features, zones)

    pairs = sorted(zip(assigned["osm_id"], assigned["zone_id"], strict=True))
    assert pairs == [(1, "est"), (1, "ovest"), (2, "est")]
