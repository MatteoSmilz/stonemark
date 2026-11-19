package io.github.matteosmilz.stonemark.tiles.layers.boundaries;

import com.onthegomap.planetiler.reader.osm.OsmRelationInfo;

public record BoundaryInfo(long id, int adminLevel) implements OsmRelationInfo {}
