package io.github.matteosmilz.stonemark.tiles.layers

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature

class TrailLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine()) return
        val trailClass = classify(source) ?: return
        val difficulty = if (trailClass == VIA_FERRATA) {
            Difficulty.VIA_FERRATA
        } else {
            Difficulty.of(source.getString("cai_scale"), source.getString("sac_scale"))
        }
        features.line(NAME)
            .setMinZoom(MIN_ZOOM)
            .setAttr("class", trailClass)
            .setAttr("name", source.getString("name"))
            .setAttr("ref", source.getString("ref"))
            .setAttr("difficulty", difficulty?.value)
            .setAttr("difficulty_source", difficulty?.source)
            .setAttr("sac_scale", source.getString("sac_scale"))
            .setAttr("trail_visibility", source.getString("trail_visibility"))
            .setAttr("via_ferrata_scale", source.getString("via_ferrata_scale"))
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        LineMerging.merge(items)

    private fun classify(source: SourceFeature): String? = when {
        source.hasTag("highway", "via_ferrata") -> VIA_FERRATA
        source.hasTag("highway", "path", "bridleway") -> PATH
        source.hasTag("highway", "footway") && source.getString("footway") !in URBAN_FOOTWAYS -> PATH
        else -> null
    }

    companion object {
        const val NAME = "trail"
        const val PATH = "path"
        const val VIA_FERRATA = "via_ferrata"
        const val MIN_ZOOM = 11

        private val URBAN_FOOTWAYS = setOf("sidewalk", "crossing", "access_aisle", "traffic_island")
    }
}
