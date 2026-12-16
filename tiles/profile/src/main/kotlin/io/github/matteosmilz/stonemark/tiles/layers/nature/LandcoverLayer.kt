package io.github.matteosmilz.stonemark.tiles.layers.nature

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.FeatureMerge
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer

class LandcoverLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBePolygon()) return
        val rule = RULES.firstOrNull { source.hasTag(it.key, it.value) } ?: return
        features.polygon(NAME)
            .setMinZoom(rule.minZoom)
            .setMinPixelSize(MIN_PIXEL_SIZE)
            .setPixelTolerance(PIXEL_TOLERANCE)
            .setPixelToleranceAtMaxZoom(PIXEL_TOLERANCE)
            .setAttr("class", rule.landcover)
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        if (zoom >= MERGE_UNTIL_ZOOM) {
            items
        } else {
            FeatureMerge.mergeNearbyPolygons(items, MIN_AREA, MIN_HOLE_AREA, MIN_DISTANCE, BUFFER)
        }

    private data class Rule(val key: String, val value: String, val landcover: String, val minZoom: Int)

    companion object {
        const val NAME = "landcover"
        const val MIN_PIXEL_SIZE = 2.0

        const val MERGE_UNTIL_ZOOM = 14
        const val MIN_AREA = 8.0
        const val MIN_HOLE_AREA = 8.0
        const val MIN_DISTANCE = 1.0
        const val PIXEL_TOLERANCE = 0.25
        const val BUFFER = 0.5

        private val RULES = listOf(
            Rule("natural", "glacier", "glacier", 4),
            Rule("natural", "wood", "wood", 6),
            Rule("landuse", "forest", "wood", 6),
            Rule("natural", "bare_rock", "rock", 6),
            Rule("natural", "scree", "scree", 7),
            Rule("natural", "shingle", "scree", 7),
            Rule("natural", "scrub", "scrub", 9),
            Rule("natural", "heath", "heath", 9),
            Rule("natural", "grassland", "grassland", 9),
            Rule("landuse", "meadow", "grassland", 9),
            Rule("landuse", "grass", "grassland", 11),
            Rule("natural", "wetland", "wetland", 10),
            Rule("landuse", "farmland", "farmland", 10),
            Rule("landuse", "orchard", "farmland", 11),
            Rule("landuse", "vineyard", "farmland", 11),
            Rule("landuse", "residential", "residential", 11),
            Rule("landuse", "quarry", "quarry", 11),
        )
    }
}
