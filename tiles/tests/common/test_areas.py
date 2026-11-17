from stonemark_tiles.common.areas import OSM_REGIONS, load


def test_areas_file_is_valid():
    areas = load()
    assert "gran-paradiso" in areas
    for area in areas.values():
        assert area.osm in OSM_REGIONS, area.name
        assert area.bounds.west < area.bounds.east, area.name
        assert area.bounds.south < area.bounds.north, area.name
