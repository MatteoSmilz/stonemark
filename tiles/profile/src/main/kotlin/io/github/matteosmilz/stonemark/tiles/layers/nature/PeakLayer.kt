package io.github.matteosmilz.stonemark.tiles.layers.nature

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.NameSink
import io.github.matteosmilz.stonemark.tiles.utils.PointDeduplication
import io.github.matteosmilz.stonemark.tiles.utils.SearchName
import kotlin.math.roundToInt

class PeakLayer(private val names: NameSink = NameSink.NONE) : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.isPoint) return
        val peakClass = classify(source) ?: return
        val peakName = source.getString("name")
        val minZoom = minZoom(peakClass, peakName) ?: return
        val ele = parseMeters(source.getString("ele"))
        val prominence = parseMeters(source.getString("prominence"))
        val famous = source.hasTag("wikidata") || source.hasTag("wikipedia")
        val importance = importance(peakClass, famous, prominence, ele)
        features.point(NAME)
            .setMinZoom(minZoom)
            .setSortKey(-importance)
            .setPointLabelGridSizeAndLimit(GRID_MAX_ZOOM, GRID_SIZE, GRID_LIMIT)
            .setBufferPixels(GRID_SIZE)
            .setAttr("class", peakClass)
            .setAttr("name", peakName)
            .setAttr("ele", ele)
            .setAttr("famous", famous)
            .setAttr("summit_cross", if (source.hasTag("summit:cross", "yes")) true else null)
        if (peakName != null) {
            SearchName.of(source, NAME, peakClass, peakName, ele = ele, importance = importance)
                ?.let(names::record)
        }
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        PointDeduplication.dropDuplicates(items, zoom, DUPLICATE_DISTANCE_METERS) { it.tags()["name"] }

    private fun classify(source: SourceFeature): String? = when {
        source.hasTag("natural", "peak", "volcano") -> PEAK
        source.hasTag("natural", "saddle") || source.hasTag("mountain_pass", "yes") -> SADDLE
        else -> null
    }

    private fun minZoom(peakClass: String, peakName: String?): Int? = when {
        peakClass == PEAK && peakName != null -> 9
        peakClass == PEAK -> 14
        peakName != null -> 12
        else -> null
    }

    companion object {
        const val NAME = "peak"
        const val PEAK = "peak"
        const val SADDLE = "saddle"

        private const val GRID_MAX_ZOOM = 12
        private const val GRID_SIZE = 64.0
        private const val GRID_LIMIT = 2

        private const val DUPLICATE_DISTANCE_METERS = 500.0

        private val NUMBER = Regex("""\d+(\.\d+)?""")

        internal fun importance(peakClass: String, famous: Boolean, prominence: Int?, ele: Int?): Int {
            var score = 0
            if (peakClass == PEAK) score += 1_000_000
            if (famous) score += 500_000
            score += ((prominence ?: 0).coerceIn(0, 3_000) / 10) * 1_000
            score += (ele ?: 0).coerceIn(0, 9_999) / 10
            return score
        }

        internal fun parseMeters(value: String?): Int? =
            value?.let { NUMBER.find(it)?.value?.toDoubleOrNull()?.roundToInt() }
    }
}
