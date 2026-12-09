package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.matteosmilz.stonemark.map.layers.MapElement
import io.github.matteosmilz.stonemark.map.layers.MapLayers
import io.github.matteosmilz.stonemark.offline.zones.ZoneItem
import io.github.matteosmilz.stonemark.offline.zones.ZoneStatus
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.maps.Style
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
fun statusColor(status: ZoneStatus): Color = when (status) {
    ZoneStatus.DOWNLOADED -> MaterialTheme.colorScheme.primary
    ZoneStatus.NEEDS_UPDATE -> NEEDS_UPDATE_COLOR
    ZoneStatus.DOWNLOADING, ZoneStatus.QUEUED, ZoneStatus.WAITING_WIFI -> StonemarkTheme.colors.location
    ZoneStatus.AVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
}

private val NEEDS_UPDATE_COLOR = Color(0xFFB7791F)

internal object ZoneOverlay {
    const val FILL = "offline-zones-fill"
    private const val SOURCE = "offline-zones"
    private const val LABEL_SOURCE = "offline-zones-labels"
    private const val LINE = "offline-zones-line"
    private const val LABEL = "offline-zones-label"
    private const val FONT = "barlow-condensed-medium"
    private const val LABEL_NEAR = "offline-zones-label-near"
    const val PADDING_PX = 48

    fun show(
        map: MapController,
        zones: List<ZoneItem>,
        colors: Map<ZoneStatus, Int>,
        halo: Int,
        selected: String?,
    ) {
        MapLayers(hidden = setOf(MapElement.TRAILS, MapElement.BUILDINGS)).applyTo(map)
        map.getStyle { style ->
            for (layer in style.layers) {
                if (layer is SymbolLayer && layer.id != LABEL && layer.id != LABEL_NEAR) {
                    layer.setProperties(PropertyFactory.visibility(Property.NONE))
                }
            }
            val shapes = zones.mapNotNull { zone -> shape(zone, colors.getValue(zone.status), zone.id == selected) }
            source(style, SOURCE).setGeoJson(FeatureCollection.fromFeatures(shapes))
            val labels = zones.map { zone -> label(zone, colors.getValue(zone.status), zone.id == selected) }
            source(style, LABEL_SOURCE).setGeoJson(FeatureCollection.fromFeatures(labels))
            if (style.getLayer(FILL) == null) addLayers(style, halo)
        }
    }

    private fun source(style: Style, id: String): GeoJsonSource =
        style.getSourceAs(id) ?: GeoJsonSource(id).also(style::addSource)

    private fun addLayers(style: Style, halo: Int) {
        style.addLayer(
            FillLayer(FILL, SOURCE).withProperties(
                PropertyFactory.fillColor(get("color")),
                PropertyFactory.fillOpacity(get("opacity")),
            ),
        )
        style.addLayer(
            LineLayer(LINE, SOURCE).withProperties(
                PropertyFactory.lineColor(get("color")),
                PropertyFactory.lineWidth(get("width")),
            ),
        )
        val text = arrayOf(
            PropertyFactory.textField(get("name")),
            PropertyFactory.textFont(arrayOf(FONT)),
            PropertyFactory.textSize(LABEL_SIZE),
            PropertyFactory.textColor(get("color")),
            PropertyFactory.textHaloColor(halo),
            PropertyFactory.textHaloWidth(LABEL_HALO),
            PropertyFactory.textPadding(LABEL_PADDING),
            PropertyFactory.symbolSortKey(get("rank")),
        )
        style.addLayer(
            SymbolLayer(LABEL, LABEL_SOURCE).withProperties(
                *text,
                PropertyFactory.textVariableAnchor(
                    arrayOf(
                        Property.TEXT_ANCHOR_CENTER,
                        Property.TEXT_ANCHOR_TOP,
                        Property.TEXT_ANCHOR_BOTTOM,
                        Property.TEXT_ANCHOR_LEFT,
                        Property.TEXT_ANCHOR_RIGHT,
                    ),
                ),
                PropertyFactory.textRadialOffset(LABEL_OFFSET),
            ).apply { maxZoom = NEAR_ZOOM },
        )
        style.addLayer(
            SymbolLayer(LABEL_NEAR, LABEL_SOURCE).withProperties(
                *text,
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_CENTER),
            ).apply { minZoom = NEAR_ZOOM },
        )
    }

    private fun shape(zone: ZoneItem, color: Int, selected: Boolean): Feature? {
        val boundary = zone.boundary ?: return null
        val properties = buildJsonObject {
            put("id", zone.id)
            put("color", hex(color))
            put(
                "opacity",
                when {
                    selected -> SELECTED_OPACITY
                    zone.status == ZoneStatus.AVAILABLE -> AVAILABLE_OPACITY
                    else -> FILL_OPACITY
                },
            )
            put(
                "width",
                when {
                    selected -> SELECTED_WIDTH
                    zone.status == ZoneStatus.AVAILABLE -> AVAILABLE_WIDTH
                    else -> LINE_WIDTH
                },
            )
            put("area", bounds(zone)?.let { it.latitudeSpan * it.longitudeSpan } ?: Double.MAX_VALUE)
        }
        return Feature.fromJson("""{"type":"Feature","geometry":$boundary,"properties":$properties}""")
    }

    private fun label(zone: ZoneItem, color: Int, selected: Boolean): Feature {
        val point = zone.label ?: center(zone.boundary)
        val geometry = """{"type":"Point","coordinates":[${point.longitude},${point.latitude}]}"""
        val properties = buildJsonObject {
            put("name", zone.name)
            put("color", hex(color))
            put(
                "rank",
                when {
                    selected -> 0
                    zone.status == ZoneStatus.AVAILABLE -> 2
                    else -> 1
                },
            )
        }
        return Feature.fromJson("""{"type":"Feature","geometry":$geometry,"properties":$properties}""")
    }

    private fun hex(color: Int) = String.format("#%06X", color and 0xFFFFFF)

    fun bounds(zone: ZoneItem): LatLngBounds? {
        val points = zone.boundary?.let { coordinates(Json.parseToJsonElement(it)) }.orEmpty()
        if (points.size < 2) return null
        return LatLngBounds.Builder().includes(points).build()
    }

    private fun center(boundary: String?): LatLng {
        val points = boundary?.let { coordinates(Json.parseToJsonElement(it)) }.orEmpty()
        if (points.isEmpty()) return LatLng(0.0, 0.0)
        return LatLngBounds.Builder().includes(points + points.first()).build().center
    }

    private fun coordinates(element: JsonElement): List<LatLng> = when (element) {
        is JsonObject -> element["coordinates"]?.let(::coordinates).orEmpty()
        is JsonArray -> {
            val numbers = element.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
            if (numbers.size >= 2 && numbers.size == element.size) {
                listOf(LatLng(numbers[1], numbers[0]))
            } else {
                element.flatMap(::coordinates)
            }
        }
        else -> emptyList()
    }

    private const val FILL_OPACITY = 0.24
    private const val AVAILABLE_OPACITY = 0.04
    private const val SELECTED_OPACITY = 0.45
    private const val LINE_WIDTH = 2.0
    private const val AVAILABLE_WIDTH = 1.2
    private const val SELECTED_WIDTH = 3.5
    private const val LABEL_SIZE = 14f
    private const val LABEL_HALO = 1.5f
    private const val LABEL_OFFSET = 0.8f
    private const val LABEL_PADDING = 4f
    private const val NEAR_ZOOM = 6f
}
