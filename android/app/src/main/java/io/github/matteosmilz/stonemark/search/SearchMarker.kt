package io.github.matteosmilz.stonemark.search

import org.maplibre.android.maps.MapLibreMap as MapController
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

object SearchMarker {
    private const val SOURCE = "search-pick"
    private const val DOT = "search-pick-dot"
    private const val LABEL = "search-pick-label"
    private const val FONT = "barlow-condensed-semibold"

    fun show(map: MapController, lat: Double, lon: Double, name: String?, color: Int, halo: Int) {
        map.getStyle { style ->
            val feature = Feature.fromGeometry(Point.fromLngLat(lon, lat)).apply {
                addStringProperty("name", name.orEmpty())
            }
            val source = style.getSourceAs<GeoJsonSource>(SOURCE) ?: GeoJsonSource(SOURCE).also(style::addSource)
            source.setGeoJson(feature)
            if (style.getLayer(DOT) != null) return@getStyle
            style.addLayer(
                CircleLayer(DOT, SOURCE).withProperties(
                    PropertyFactory.circleRadius(8f),
                    PropertyFactory.circleColor(color),
                    PropertyFactory.circleStrokeColor(halo),
                    PropertyFactory.circleStrokeWidth(3f),
                ),
            )
            style.addLayer(
                SymbolLayer(LABEL, SOURCE).withProperties(
                    PropertyFactory.textField(get("name")),
                    PropertyFactory.textFont(arrayOf(FONT)),
                    PropertyFactory.textSize(15f),
                    PropertyFactory.textColor(color),
                    PropertyFactory.textHaloColor(halo),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                    PropertyFactory.textOffset(arrayOf(0f, 1f)),
                    PropertyFactory.textAllowOverlap(true),
                ),
            )
        }
    }

    fun clear(map: MapController) {
        map.getStyle { style ->
            style.getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }
    }
}
