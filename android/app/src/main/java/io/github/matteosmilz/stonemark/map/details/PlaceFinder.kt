package io.github.matteosmilz.stonemark.map.details

import android.graphics.PointF
import android.graphics.RectF
import android.util.Log
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap as MapController
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.sources.VectorSource

object PlaceFinder {
    private const val TAG = "StonemarkPlace"
    private const val SOURCE = "osm"
    private val SOURCE_LAYERS = arrayOf("poi", "peak", "place", "natural_label", "park")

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
        Log.d(
            TAG,
            "toccato ${nearest.second.name} (${nearest.second.featureClass}), id del tassello ${nearest.first.id()}",
        )
        return nearest.second
    }

    fun details(map: MapController, place: Place): Place? {
        val osm = place.osm ?: return null
        val name = place.name ?: return null
        val source = map.style?.getSourceAs<VectorSource>(SOURCE) ?: return null
        val filter = Expression.eq(Expression.get("name"), Expression.literal(name))
        val tileId = osm.tileId.toString()
        val feature = source.querySourceFeatures(SOURCE_LAYERS, filter).firstOrNull { it.id() == tileId } ?: return null
        return Place.from(feature)
    }

    private fun distance(a: PointF, b: PointF): Float = PointF.length(a.x - b.x, a.y - b.y)
}
