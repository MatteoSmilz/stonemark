package io.github.matteosmilz.stonemark.tiles.layers.transport

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.LineMerging

class RoadLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine()) return
        val highway = source.getString("highway") ?: return
        val road = ROADS[highway] ?: return
        features.line(NAME)
            .setMinZoom(road.minZoom)
            .setAttr("class", road.roadClass)
            .setAttr("name", source.getString("name"))
            .setAttr("ref", source.getString("ref"))
            .setAttr("structure", structure(source))
            .setAttr("tracktype", if (road.roadClass == "track") source.getString("tracktype") else null)
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        LineMerging.merge(items)

    private fun structure(source: SourceFeature): String? = when {
        source.hasTag("bridge") && !source.hasTag("bridge", "no") -> "bridge"
        source.hasTag("tunnel") && !source.hasTag("tunnel", "no") -> "tunnel"
        else -> null
    }

    private data class Road(val roadClass: String, val minZoom: Int)

    companion object {
        const val NAME = "road"

        private val ROADS = mapOf(
            "motorway" to Road("motorway", 6),
            "motorway_link" to Road("motorway", 6),
            "trunk" to Road("trunk", 7),
            "trunk_link" to Road("trunk", 7),
            "primary" to Road("primary", 8),
            "primary_link" to Road("primary", 8),
            "secondary" to Road("secondary", 9),
            "secondary_link" to Road("secondary", 9),
            "tertiary" to Road("tertiary", 10),
            "tertiary_link" to Road("tertiary", 10),
            "unclassified" to Road("minor", 11),
            "residential" to Road("minor", 13),
            "living_street" to Road("minor", 13),
            "track" to Road("track", 12),
            "service" to Road("service", 13),
        )
    }
}
