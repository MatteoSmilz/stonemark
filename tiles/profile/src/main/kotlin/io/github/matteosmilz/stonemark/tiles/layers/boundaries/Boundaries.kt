package io.github.matteosmilz.stonemark.tiles.layers.boundaries

import com.onthegomap.planetiler.reader.osm.OsmElement

object Boundaries {

    const val COUNTRY = 2
    const val REGION = 4
    private val LEVELS = setOf(COUNTRY, REGION)

    fun fromRelation(relation: OsmElement.Relation): BoundaryInfo? {
        if (!relation.hasTag("type", "boundary") || !relation.hasTag("boundary", "administrative")) return null
        val level = relation.getString("admin_level")?.toIntOrNull() ?: return null
        return if (level in LEVELS) BoundaryInfo(relation.id(), level) else null
    }
}
