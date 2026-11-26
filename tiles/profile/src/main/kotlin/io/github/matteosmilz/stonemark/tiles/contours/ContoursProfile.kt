package io.github.matteosmilz.stonemark.tiles.contours

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.Profile
import com.onthegomap.planetiler.reader.SourceFeature
import kotlin.math.roundToInt

class ContoursProfile : Profile {

    override fun processFeature(source: SourceFeature, features: FeatureCollector) {
        val layer = source.sourceLayer
        val zooms = LAYER_ZOOMS[layer] ?: return
        if (!source.canBeLine()) return
        val ele = (source.getTag("ele") as? Number)?.toDouble()?.roundToInt() ?: return
        if (!keep(ele)) return
        features.line(layer)
            .setMinZoom(zooms.first)
            .setMaxZoom(zooms.last)
            .setPixelTolerance(PIXEL_TOLERANCE)
            .setPixelToleranceAtMaxZoom(PIXEL_TOLERANCE)
            .setAttr("ele", ele)
            .setAttr("glacier", isGlacier(source.getTag("glacier")))
    }

    override fun name(): String = "Stonemark: curve di livello"

    override fun description(): String = "Curve di livello di Stonemark"

    override fun attribution(): String =
        """<a href="https://tinitaly.pi.ingv.it/">TINITALY/1.1, INGV (CC BY 4.0)</a>"""

    companion object {
        val LAYER_ZOOMS = mapOf(
            "contour_index" to 11..12,
            "contour" to 13..13,
        )

        private const val PIXEL_TOLERANCE = 0.25

        private const val MIN_ELEVATION_M = 0

        internal fun keep(ele: Int): Boolean = ele > MIN_ELEVATION_M

        internal fun isGlacier(value: Any?): Boolean = when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> value == "true" || value == "1"
            else -> false
        }
    }
}
