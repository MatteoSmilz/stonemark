package io.github.matteosmilz.stonemark.tracking.screen

import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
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

    private const val LINE_WIDTH = 4.5f
    private const val HALO_WIDTH = 8f

    fun show(map: MapController, track: List<TrackSegment>, color: Int, haloColor: Int) {
        map.getStyle { style ->
            val lines = track
                .filter { it.lat.size >= 2 }
                .map { segment -> segment.lat.indices.map { Point.fromLngLat(segment.lon[it], segment.lat[it]) } }
            val source = style.getSourceAs<GeoJsonSource>(SOURCE) ?: GeoJsonSource(SOURCE).also(style::addSource)
            source.setGeoJson(Feature.fromGeometry(MultiLineString.fromLngLats(lines)))
            if (style.getLayer(LINE) != null) return@getStyle
            val above = style.layers.lastOrNull { it !is SymbolLayer }?.id
            val halo = line(HALO, haloColor, HALO_WIDTH)
            if (above != null) style.addLayerAbove(halo, above) else style.addLayer(halo)
            style.addLayerAbove(line(LINE, color, LINE_WIDTH), HALO)
        }
    }

    fun clear(map: MapController) {
        map.getStyle { style ->
            style.getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }
    }

    private fun line(id: String, color: Int, width: Float) = LineLayer(id, SOURCE).withProperties(
        lineColor(color),
        lineWidth(width),
        lineCap(Property.LINE_CAP_ROUND),
        lineJoin(Property.LINE_JOIN_ROUND),
    )
}
