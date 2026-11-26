package io.github.matteosmilz.stonemark.tiles.layers.nature

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.LineMerging
import io.github.matteosmilz.stonemark.tiles.utils.NameSink
import io.github.matteosmilz.stonemark.tiles.utils.SearchName

class WaterwayLayer(private val names: NameSink = NameSink.NONE) : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine()) return
        val waterway = source.getString("waterway") ?: return
        val minZoom = MIN_ZOOMS[waterway] ?: return
        val waterwayName = source.getString("name")
        features.line(NAME)
            .setMinZoom(minZoom)
            .setAttr("class", waterway)
            .setAttr("name", waterwayName)
            .setAttr("intermittent", source.hasTag("intermittent", "yes"))
        if (waterwayName != null) {
            SearchName.of(source, NAME, waterway, waterwayName, importance = IMPORTANCE.getValue(waterway))
                ?.let(names::record)
        }
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        LineMerging.merge(items)

    companion object {
        const val NAME = "waterway"

        val MIN_ZOOMS = mapOf(
            "river" to 8,
            "canal" to 11,
            "stream" to 12,
            "ditch" to 14,
            "drain" to 14,
        )

        private val IMPORTANCE = mapOf(
            "river" to 4,
            "canal" to 3,
            "stream" to 2,
            "ditch" to 1,
            "drain" to 1,
        )
    }
}
