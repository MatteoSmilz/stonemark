package io.github.matteosmilz.stonemark.tiles.layers.trails

import com.onthegomap.planetiler.reader.osm.OsmElement

object HikingRoutes {

    private val NETWORK_RANK = mapOf("iwn" to 0, "nwn" to 1, "rwn" to 2, "lwn" to 3)

    fun fromRelation(relation: OsmElement.Relation): RouteInfo? {
        if (!relation.hasTag("type", "route") || !relation.hasTag("route", "hiking", "foot")) return null
        return RouteInfo(
            relation.id(),
            relation.getString("ref"),
            relation.getString("name"),
            relation.getString("network"),
        )
    }

    fun refs(routes: List<RouteInfo>): String? =
        routes.mapNotNull { it.ref()?.trim()?.takeIf { ref -> ref.isNotEmpty() } }
            .distinct()
            .sorted()
            .joinToString(";")
            .ifEmpty { null }

    fun network(routes: List<RouteInfo>): String? =
        routes.mapNotNull { it.network() }.minByOrNull { NETWORK_RANK[it] ?: Int.MAX_VALUE }

    fun name(routes: List<RouteInfo>): String? =
        routes.singleOrNull()?.name()
}
