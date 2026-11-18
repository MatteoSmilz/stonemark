package io.github.matteosmilz.stonemark.tiles.layers.nature

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer

class WaterLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (source.source == SEA_SOURCE) {
            features.polygon(NAME)
                .setMinZoom(SEA_MIN_ZOOM)
                .setAttr("class", SEA)
            return
        }
        if (!source.canBePolygon() || !isWater(source)) return
        if (!source.canBePolygon() || !isWater(source)) return
        features.polygon(NAME)
            .setMinZoom(MIN_ZOOM)
            .setMinPixelSize(MIN_PIXEL_SIZE)
            .setAttr("class", waterClass(source))
    }

    private fun isWater(source: SourceFeature): Boolean =
        source.hasTag("natural", "water") ||
            source.hasTag("waterway", "riverbank") ||
            source.hasTag("landuse", "reservoir")

    private fun waterClass(source: SourceFeature): String =
        if (source.hasTag("water", "river") || source.hasTag("waterway", "riverbank")) "river" else "lake"

    companion object {
        const val NAME = "water"
        const val MIN_ZOOM = 6
        const val MIN_PIXEL_SIZE = 2.0

        const val SEA_SOURCE = "water_polygons"
        const val SEA = "sea"
        const val SEA_MIN_ZOOM = 0
    }
}
