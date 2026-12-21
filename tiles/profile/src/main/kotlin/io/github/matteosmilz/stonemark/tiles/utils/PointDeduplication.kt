package io.github.matteosmilz.stonemark.tiles.utils

import com.onthegomap.planetiler.VectorTile
import kotlin.math.cos
import kotlin.math.pow
import org.locationtech.jts.geom.Coordinate

object PointDeduplication {

    private const val REFERENCE_LATITUDE = 44.0

    private const val EQUATOR_METERS_PER_PIXEL_AT_ZOOM_0 = 156_543.03

    fun metersPerPixel(zoom: Int): Double =
        EQUATOR_METERS_PER_PIXEL_AT_ZOOM_0 * cos(Math.toRadians(REFERENCE_LATITUDE)) / 2.0.pow(zoom)

    fun dropDuplicates(
        items: List<VectorTile.Feature>,
        zoom: Int,
        distanceMeters: Double,
        key: (VectorTile.Feature) -> Any?,
    ): List<VectorTile.Feature> {
        val maxDistance = distanceMeters / metersPerPixel(zoom)
        val kept = mutableListOf<Kept>()
        for (item in items) {
            val itemKey = key(item)
            val position = item.geometry().decode().centroid.coordinate
            val duplicate =
                itemKey != null && kept.any { it.key == itemKey && it.position.distance(position) <= maxDistance }
            if (!duplicate) kept += Kept(item, itemKey, position)
        }
        return kept.map { it.item }
    }

    private class Kept(val item: VectorTile.Feature, val key: Any?, val position: Coordinate)
}
