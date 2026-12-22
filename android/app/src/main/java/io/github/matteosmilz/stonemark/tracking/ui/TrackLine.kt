package io.github.matteosmilz.stonemark.tracking.ui

import org.maplibre.android.maps.MapLibreMap as MapController
import org.maplibre.android.maps.Style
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

object TrackLine {
    private const val SOURCE = "recorded-track"
    private const val HALO = "recorded-track-halo"
    private const val LINE = "recorded-track-line"
    private const val REMOVED_SOURCE = "recorded-track-removed"
    private const val REMOVED = "recorded-track-removed"
    private const val ENDS_SOURCE = "recorded-track-ends"
    private const val ENDS = "recorded-track-ends"
    private const val KIND = "kind"
    private const val START = "start"
    private const val FINISH = "finish"
    private const val MARKER_SOURCE = "recorded-track-marker"
    private const val MARKER = "recorded-track-marker"
    private const val LOCATION_LAYERS = "mapbox-location"

    private const val LINE_WIDTH = 4.5f
    private const val HALO_WIDTH = 8f
    private const val END_RADIUS = 6f
    private const val END_STROKE = 2.5f
    private const val MARKER_RADIUS = 7f

    data class Ends(val start: Int, val finish: Int)

    fun show(map: MapController, track: List<TrackSegment>, color: Int, haloColor: Int, ends: Ends? = null) {
        map.getStyle { style ->
            val lines = lines(track)
            source(style, SOURCE).setGeoJson(Feature.fromGeometry(MultiLineString.fromLngLats(lines)))
            if (style.getLayer(LINE) == null) {
                val above = anchor(style)
                val halo = line(HALO, SOURCE, haloColor, HALO_WIDTH)
                if (above != null) style.addLayerAbove(halo, above) else style.addLayer(halo)
                style.addLayerAbove(line(LINE, SOURCE, color, LINE_WIDTH), HALO)
            }
            if (ends != null) showEnds(style, lines, ends, haloColor)
        }
    }

    fun showRemoved(map: MapController, removed: List<TrackSegment>, color: Int) {
        map.getStyle { style ->
            source(style, REMOVED_SOURCE).setGeoJson(Feature.fromGeometry(MultiLineString.fromLngLats(lines(removed))))
            if (style.getLayer(REMOVED) == null && style.getLayer(HALO) != null) {
                style.addLayerBelow(line(REMOVED, REMOVED_SOURCE, color, LINE_WIDTH), HALO)
            }
        }
    }

    fun showMarker(map: MapController, lat: Double?, lon: Double?, color: Int, haloColor: Int) {
        map.getStyle { style ->
            val source = source(style, MARKER_SOURCE)
            if (lat == null || lon == null) {
                source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
                return@getStyle
            }
            source.setGeoJson(Feature.fromGeometry(Point.fromLngLat(lon, lat)))
            if (style.getLayer(MARKER) != null) return@getStyle
            val marker = CircleLayer(MARKER, MARKER_SOURCE).withProperties(
                circleRadius(MARKER_RADIUS),
                circleColor(color),
                circleStrokeColor(haloColor),
                circleStrokeWidth(END_STROKE),
            )
            if (style.getLayer(ENDS) != null) style.addLayerAbove(marker, ENDS) else style.addLayer(marker)
        }
    }

    fun clear(map: MapController) {
        map.getStyle { style ->
            val empty = FeatureCollection.fromFeatures(emptyList())
            for (id in listOf(
                SOURCE,
                REMOVED_SOURCE,
                ENDS_SOURCE,
                MARKER_SOURCE,
            )) {
                style.getSourceAs<GeoJsonSource>(id)?.setGeoJson(empty)
            }
        }
    }

    private fun lines(track: List<TrackSegment>): List<List<Point>> = track
        .filter { it.lat.size >= 2 }
        .map { segment -> segment.lat.indices.map { Point.fromLngLat(segment.lon[it], segment.lat[it]) } }

    private fun source(style: Style, id: String): GeoJsonSource =
        style.getSourceAs(id) ?: GeoJsonSource(id).also(style::addSource)

    private fun showEnds(style: Style, lines: List<List<Point>>, ends: Ends, haloColor: Int) {
        val first = lines.firstOrNull()?.firstOrNull() ?: return
        val last = lines.last().last()
        val features = listOf(
            Feature.fromGeometry(first).apply { addStringProperty(KIND, START) },
            Feature.fromGeometry(last).apply { addStringProperty(KIND, FINISH) },
        )
        source(style, ENDS_SOURCE).setGeoJson(FeatureCollection.fromFeatures(features))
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

    private fun line(id: String, source: String, color: Int, width: Float) = LineLayer(id, source).withProperties(
        lineColor(color),
        lineWidth(width),
        lineCap(Property.LINE_CAP_ROUND),
        lineJoin(Property.LINE_JOIN_ROUND),
    )

    private fun anchor(style: Style): String? = style.layers
        .filterNot { it.id.startsWith(LOCATION_LAYERS) }
        .lastOrNull { it !is SymbolLayer || it.isLineDecoration() }
        ?.id

    private fun SymbolLayer.isLineDecoration(): Boolean =
        symbolPlacement.value?.startsWith(Property.SYMBOL_PLACEMENT_LINE) == true && textField.isNull
}
