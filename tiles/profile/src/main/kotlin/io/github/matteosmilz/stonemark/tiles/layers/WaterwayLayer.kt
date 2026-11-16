package io.github.matteosmilz.stonemark.tiles.layers

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.FeatureMerge
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature

class WaterwayLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine()) return
        val waterway = source.getString("waterway") ?: return
        val minZoom = MIN_ZOOMS[waterway] ?: return
        features.line(NAME)
            .setMinZoom(minZoom)
            .setAttr("class", waterway)
            .setAttr("name", source.getString("name"))
            .setAttr("intermittent", source.hasTag("intermittent", "yes"))
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        FeatureMerge.mergeLineStrings(items, MIN_LENGTH, TOLERANCE, BUFFER)

    companion object {
        const val NAME = "waterway"

        const val MIN_LENGTH = 0.5
        const val TOLERANCE = 0.1
        const val BUFFER = 4.0

        val MIN_ZOOMS = mapOf(
            "river" to 8,
            "canal" to 11,
            "stream" to 12,
            "ditch" to 14,
            "drain" to 14,
        )
    }
}
