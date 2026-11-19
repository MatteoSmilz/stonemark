package io.github.matteosmilz.stonemark.tiles.layers.transport

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.LineMerging

class RailwayLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine()) return
        val railway = classify(source) ?: return
        val isService = source.getString("service") in SERVICE_TRACKS
        features.line(NAME)
            .setMinZoom(if (isService) SERVICE_MIN_ZOOM else railway.minZoom)
            .setAttr("class", railway.railClass)
            .setAttr("service", if (isService) true else null)
            .setAttr("structure", structure(source))
            .setAttr("name", source.getString("name"))
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        LineMerging.merge(items)

    private fun classify(source: SourceFeature): Railway? = when {
        source.hasTag("railway", "rail") -> RAIL
        source.hasTag("railway", "narrow_gauge") -> NARROW_GAUGE
        source.hasTag("railway", "funicular") -> FUNICULAR
        else -> null
    }

    private fun structure(source: SourceFeature): String? = when {
        source.hasTag("tunnel", "yes") -> "tunnel"
        source.hasTag("bridge", "yes", "viaduct") -> "bridge"
        else -> null
    }

    private data class Railway(val railClass: String, val minZoom: Int)

    companion object {
        const val NAME = "railway"

        private val RAIL = Railway("rail", 8)
        private val NARROW_GAUGE = Railway("narrow_gauge", 10)
        private val FUNICULAR = Railway("funicular", 12)

        private val SERVICE_TRACKS = setOf("siding", "yard", "spur", "crossover")
        private const val SERVICE_MIN_ZOOM = 13
    }
}
