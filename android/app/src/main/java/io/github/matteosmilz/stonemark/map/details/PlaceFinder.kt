package io.github.matteosmilz.stonemark.map.details

import android.graphics.PointF
import android.graphics.RectF
import android.util.Log
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap as MapController

object PlaceFinder {
    private const val TAG = "StonemarkPlace"

    private val LAYERS = arrayOf(
        "poi", "poi-detail", "poi-hut", "poi-lift", "peak", "peak-famous",
        "place-label", "label-water", "label-relief", "label-park",
    )

    fun at(map: MapController, point: LatLng, radiusPx: Float): Place? {
        val screen = map.projection.toScreenLocation(point)
        val box = RectF(screen.x - radiusPx, screen.y - radiusPx, screen.x + radiusPx, screen.y + radiusPx)
        val nearest = map.queryRenderedFeatures(box, *LAYERS)
            .mapNotNull { feature -> Place.from(feature)?.let { feature to it } }
            .minByOrNull { (_, place) -> distance(screen, map.projection.toScreenLocation(place.position)) }
            ?: return null
        Log.d(TAG, "toccato ${nearest.second.name} (${nearest.second.featureClass}), id del tassello ${nearest.first.id()}")
        return nearest.second
    }

    private fun distance(a: PointF, b: PointF): Float = PointF.length(a.x - b.x, a.y - b.y)
}
