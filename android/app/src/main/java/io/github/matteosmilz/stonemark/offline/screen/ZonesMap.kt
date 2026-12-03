package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import io.github.matteosmilz.stonemark.map.MapLibreMap
import io.github.matteosmilz.stonemark.map.layers.MapElement
import io.github.matteosmilz.stonemark.map.layers.MapLayers
import io.github.matteosmilz.stonemark.offline.ZoneItem
import io.github.matteosmilz.stonemark.offline.ZoneStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
fun statusColor(status: ZoneStatus) = when (status) {
    ZoneStatus.DOWNLOADED -> MaterialTheme.colorScheme.primary
    ZoneStatus.NEEDS_UPDATE -> NEEDS_UPDATE_COLOR
}

@Composable
fun ZonesMap(style: Style.Builder, zones: List<ZoneItem>, modifier: Modifier = Modifier) {
    var map by remember { mutableStateOf<MapController?>(null) }
    val colors = ZoneStatus.entries.associateWith { statusColor(it).toArgb() }
    val halo = MaterialTheme.colorScheme.surface.toArgb()
    LaunchedEffect(map, zones) {
        map?.let { ZonesOverlay.show(it, zones, colors, halo) }
    }
    MapLibreMap(style = style, initialCamera = ITALY, modifier = modifier, onMapReady = { map = it })
}

private object ZonesOverlay {
    private const val SOURCE = "offline-zones"
    private const val FILL = "offline-zones-fill"
    private const val LINE = "offline-zones-line"
    private const val LABEL = "offline-zones-label"
    private const val LABEL_SOURCE = "offline-zones-labels"
    private const val FONT = "barlow-condensed-medium"
    private const val PADDING_PX = 48

    fun show(map: MapController, zones: List<ZoneItem>, colors: Map<ZoneStatus, Int>, halo: Int) {
        map.uiSettings.setAllGesturesEnabled(false)
        MapLayers(hidden = setOf(MapElement.TRAILS, MapElement.BUILDINGS)).applyTo(map)
        map.getStyle { style ->
            for (layer in style.layers) {
                if (layer is SymbolLayer && layer.id != LABEL) {
                    layer.setProperties(PropertyFactory.visibility(Property.NONE))
                }
            }
            val features = zones.mapNotNull { zone -> feature(zone, colors.getValue(zone.status)) }
            val source = style.getSourceAs<GeoJsonSource>(SOURCE) ?: GeoJsonSource(SOURCE).also(style::addSource)
            source.setGeoJson(FeatureCollection.fromFeatures(features))
            val labels = zones.map { zone -> labelFeature(zone, colors.getValue(zone.status)) }
            val labelSource = style.getSourceAs<GeoJsonSource>(LABEL_SOURCE)
                ?: GeoJsonSource(LABEL_SOURCE).also(style::addSource)
            labelSource.setGeoJson(FeatureCollection.fromFeatures(labels))
            if (style.getLayer(FILL) == null) addLayers(style, halo)
            frame(map, zones)
        }
    }

    private fun addLayers(style: Style, halo: Int) {
        style.addLayer(
            FillLayer(FILL, SOURCE).withProperties(
                PropertyFactory.fillColor(get("color")),
                PropertyFactory.fillOpacity(FILL_OPACITY),
            ),
        )
        style.addLayer(
            LineLayer(LINE, SOURCE).withProperties(
                PropertyFactory.lineColor(get("color")),
                PropertyFactory.lineWidth(LINE_WIDTH),
            ),
        )
        style.addLayer(
            SymbolLayer(LABEL, LABEL_SOURCE).withProperties(
                PropertyFactory.textField(get("name")),
                PropertyFactory.textFont(arrayOf(FONT)),
                PropertyFactory.textSize(LABEL_SIZE),
                PropertyFactory.textColor(get("color")),
                PropertyFactory.textHaloColor(halo),
                PropertyFactory.textHaloWidth(LABEL_HALO),
                PropertyFactory.textAllowOverlap(true),
            ),
        )
    }

    private fun feature(zone: ZoneItem, color: Int): Feature? {
        val boundary = zone.boundary ?: return null
        val properties = buildJsonObject {
            put("name", zone.name)
            put("color", String.format("#%06X", color and 0xFFFFFF))
        }
        return Feature.fromJson("""{"type":"Feature","geometry":$boundary,"properties":$properties}""")
    }
    private fun labelFeature(zone: ZoneItem, color: Int): Feature {
        val point = zone.label ?: center(zone.boundary)
        val geometry = """{"type":"Point","coordinates":[${point.longitude},${point.latitude}]}"""
        val properties = buildJsonObject {
            put("name", zone.name)
            put("color", String.format("#%06X", color and 0xFFFFFF))
        }
        return Feature.fromJson("""{"type":"Feature","geometry":$geometry,"properties":$properties}""")
    }

    private fun center(boundary: String?): LatLng {
        val points = boundary?.let { coordinates(Json.parseToJsonElement(it)) }.orEmpty()
        if (points.isEmpty()) return LatLng(0.0, 0.0)
        return LatLngBounds.Builder().includes(points + points.first()).build().center
    }

    private fun frame(map: MapController, zones: List<ZoneItem>) {
        val points = zones.mapNotNull { it.boundary }.flatMap { coordinates(Json.parseToJsonElement(it)) }
        if (points.size < 2) return
        val bounds = LatLngBounds.Builder().includes(points).build()
        map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, PADDING_PX))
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

    private const val FILL_OPACITY = 0.24f
    private const val LINE_WIDTH = 2f
    private const val LABEL_SIZE = 14f
    private const val LABEL_HALO = 1.5f
}

private val NEEDS_UPDATE_COLOR = androidx.compose.ui.graphics.Color(0xFFB7791F)
private val ITALY = CameraPosition.Builder().target(LatLng(42.5, 12.5)).zoom(4.5).build()
