package io.github.matteosmilz.stonemark.tiles.layers.boundaries

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.LineMerging


class BoundaryLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine() || source.hasTag("maritime", "yes")) return
        val level = source.relationInfo(BoundaryInfo::class.java).minOfOrNull { it.relation().adminLevel() } ?: return
        val isCountry = level == Boundaries.COUNTRY
        features.line(NAME)
            .setMinZoom(if (isCountry) COUNTRY_MIN_ZOOM else REGION_MIN_ZOOM)
            .setAttr("class", if (isCountry) "country" else "region")
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        LineMerging.merge(items)

    companion object {
        const val NAME = "boundary"
        const val COUNTRY_MIN_ZOOM = 0
        const val REGION_MIN_ZOOM = 7
    }
}
