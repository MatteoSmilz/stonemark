package io.github.matteosmilz.stonemark.tiles.layers.trails;

import com.onthegomap.planetiler.reader.osm.OsmRelationInfo;

public record RouteInfo(long id, String ref, String name, String network) implements OsmRelationInfo {}
