package io.github.matteosmilz.stonemark.tiles.layers.places

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.FeatureMerge
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.geo.GeometryException
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import kotlin.math.pow
import kotlin.math.sqrt

class BuildingLayer(private val settlements: Settlements = Settlements()) : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBePolygon() || !source.hasTag("building") || source.hasTag("building", "no")) return
        val feature = features.polygon(NAME)
            .setMinZoom(MIN_ZOOM)
            .setMinPixelSize(MIN_PIXEL_SIZE)
            .setPixelTolerance(PIXEL_TOLERANCE)
            .setPixelToleranceAtMaxZoom(PIXEL_TOLERANCE)
        if (isSmallAtDetailZoom(source) && isInSettlement(source)) {
            feature.setMinPixelSizeAtMaxZoom(MIN_PIXEL_SIZE_IN_VILLAGES)
        }
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        if (zoom < DETAIL_ZOOM) {
            FeatureMerge.mergeNearbyPolygons(items, BLOCK_MIN_AREA, BLOCK_MIN_AREA, BLOCK_DISTANCE, BLOCK_DISTANCE)
        } else {
            FeatureMerge.mergeMultiPolygon(items)
        }

    private fun isSmallAtDetailZoom(source: SourceFeature): Boolean = try {
        val sizeInPixels = sqrt(source.area()) * TILE_PIXELS * 2.0.pow(DETAIL_ZOOM)
        sizeInPixels < MIN_PIXEL_SIZE_IN_VILLAGES
    } catch (error: GeometryException) {
        false
    }

    private fun isInSettlement(source: SourceFeature): Boolean {
        val location = source.latLonGeometry().centroid
        return settlements.contains(location.x, location.y)
    }

    companion object {
        const val NAME = "building"

        const val MIN_ZOOM = 12
        const val DETAIL_ZOOM = 14
        private const val MIN_PIXEL_SIZE = 0.5
        const val MIN_PIXEL_SIZE_IN_VILLAGES = 1.0
        private const val PIXEL_TOLERANCE = 0.25
        private const val TILE_PIXELS = 256.0

        private const val BLOCK_DISTANCE = 1.0
        private const val BLOCK_MIN_AREA = 2.0
    }
}
