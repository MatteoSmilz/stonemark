package io.github.matteosmilz.stonemark.tiles.layers.boundaries

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer

class ParkLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBePolygon()) return
        val name = source.getString("name") ?: return
        val parkClass = classify(source) ?: return
        features.polygon(NAME)
            .setMinZoom(MIN_ZOOM)
            .setMinPixelSize(MIN_PIXEL_SIZE)
            .setAttr("class", parkClass)
        features.pointOnSurface(NAME)
            .setMinZoom(LABEL_MIN_ZOOM)
            .setAttr("class", parkClass)
            .setAttr("name", name)
    }

    private fun classify(source: SourceFeature): String? = when {
        source.hasTag("boundary", "national_park") -> NATIONAL
        source.hasTag("boundary", "protected_area") && source.getString("protect_class") == "2" -> NATIONAL
        source.hasTag("boundary", "protected_area") && source.getString("protect_class") == "5" -> REGIONAL
        else -> null
    }

    companion object {
        const val NAME = "park"
        const val NATIONAL = "national_park"
        const val REGIONAL = "regional_park"
        const val MIN_ZOOM = 8
        const val LABEL_MIN_ZOOM = 9
        private const val MIN_PIXEL_SIZE = 4.0
    }
}
