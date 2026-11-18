package io.github.matteosmilz.stonemark.tiles.layers.places

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.FeatureMerge
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer

class BuildingLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBePolygon() || !source.hasTag("building") || source.hasTag("building", "no")) return
        features.polygon(NAME)
            .setMinZoom(MIN_ZOOM)
            .setMinPixelSize(MIN_PIXEL_SIZE)
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        if (zoom < DETAIL_ZOOM) {
            FeatureMerge.mergeNearbyPolygons(items, BLOCK_MIN_AREA, BLOCK_MIN_AREA, BLOCK_DISTANCE, BLOCK_DISTANCE)
        } else {
            FeatureMerge.mergeMultiPolygon(items)
        }

    companion object {
        const val NAME = "building"
        const val MIN_ZOOM = 12
        const val DETAIL_ZOOM = 14
        private const val MIN_PIXEL_SIZE = 0.5
        private const val BLOCK_DISTANCE = 1.0
        private const val BLOCK_MIN_AREA = 2.0
    }
}
