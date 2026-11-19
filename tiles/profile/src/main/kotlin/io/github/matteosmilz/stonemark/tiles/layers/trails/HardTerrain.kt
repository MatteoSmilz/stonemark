package io.github.matteosmilz.stonemark.tiles.layers.trails

import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.TopologyException
import org.locationtech.jts.index.strtree.STRtree
import org.locationtech.jts.operation.union.UnaryUnionOp

class HardTerrain(areas: List<Geometry> = emptyList()) {

    private val index = STRtree().also { tree ->
        for (area in areas) {
            tree.insert(area.envelopeInternal, area)
        }
        tree.build()
    }

    fun coversMostOf(line: Geometry): Boolean {
        if (line.length == 0.0) return false
        val candidates = index.query(line.envelopeInternal).map { it as Geometry }
        if (candidates.isEmpty()) return false
        return try {
            val inside = UnaryUnionOp.union(candidates.map { line.intersection(it) }) ?: return false
            inside.length / line.length >= MIN_SHARE
        } catch (error: TopologyException) {
            false
        }
    }

    companion object {
        const val MIN_SHARE = 0.5
    }
}
