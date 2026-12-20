package io.github.matteosmilz.stonemark.tracking.ui

import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point
import uniffi.stonemark_ffi.TrackSegment
import org.maplibre.android.maps.MapLibreMap as MapController

object TrackLine {
    private const val SOURCE = "recorded-track"
    private const val HALO = "recorded-track-halo"
    private const val LINE = "recorded-track-line"
    private const val ENDS_SOURCE = "recorded-track-ends"
    private const val ENDS = "recorded-track-ends"
    private const val KIND = "kind"
    private const val START = "start"
    private const val FINISH = "finish"

    private const val LINE_WIDTH = 4.5f
    private const val HALO_WIDTH = 8f
    private const val END_RADIUS = 6f
    private const val END_STROKE = 2.5f

    data class Ends(val start: Int, val finish: Int)

    fun show(map: MapController, track: List<TrackSegment>, color: Int, haloColor: Int, ends: Ends? = null) {
        map.getStyle { style ->
            val lines = track
                .filter { it.lat.size >= 2 }
                .map { segment -> segment.lat.indices.map { Point.fromLngLat(segment.lon[it], segment.lat[it]) } }
            val source = style.getSourceAs<GeoJsonSource>(SOURCE) ?: GeoJsonSource(SOURCE).also(style::addSource)
            source.setGeoJson(Feature.fromGeometry(MultiLineString.fromLngLats(lines)))
            if (style.getLayer(LINE) == null) {
                val above = style.layers.lastOrNull { it !is SymbolLayer }?.id
                val halo = line(HALO, haloColor, HALO_WIDTH)
                if (above != null) style.addLayerAbove(halo, above) else style.addLayer(halo)
                style.addLayerAbove(line(LINE, color, LINE_WIDTH), HALO)
            }
            if (ends != null) showEnds(style, lines, ends, haloColor)
        }
    }

    fun clear(map: MapController) {
        map.getStyle { style ->
            val empty = FeatureCollection.fromFeatures(emptyList())
            style.getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(empty)
            style.getSourceAs<GeoJsonSource>(ENDS_SOURCE)?.setGeoJson(empty)
        }
    }

    private fun showEnds(style: org.maplibre.android.maps.Style, lines: List<List<Point>>, ends: Ends, haloColor: Int) {
        val first = lines.firstOrNull()?.firstOrNull() ?: return
        val last = lines.last().last()
        val features = listOf(
            Feature.fromGeometry(first).apply { addStringProperty(KIND, START) },
            Feature.fromGeometry(last).apply { addStringProperty(KIND, FINISH) },
        )
        val source = style.getSourceAs<GeoJsonSource>(ENDS_SOURCE) ?: GeoJsonSource(ENDS_SOURCE).also(style::addSource)
        source.setGeoJson(FeatureCollection.fromFeatures(features))
        if (style.getLayer(ENDS) != null) return
        style.addLayerAbove(
            CircleLayer(ENDS, ENDS_SOURCE).withProperties(
                circleRadius(END_RADIUS),
                circleColor(
                    Expression.match(
                        Expression.get(KIND),
                        Expression.color(ends.finish),
                        Expression.stop(START, Expression.color(ends.start)),
                    ),
                ),
                circleStrokeColor(haloColor),
                circleStrokeWidth(END_STROKE),
            ),
            LINE,
        )
    }

    private fun line(id: String, color: Int, width: Float) = LineLayer(id, SOURCE).withProperties(
        lineColor(color),
        lineWidth(width),
        lineCap(Property.LINE_CAP_ROUND),
        lineJoin(Property.LINE_JOIN_ROUND),
    )
}
