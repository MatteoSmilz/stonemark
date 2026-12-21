package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import io.github.matteosmilz.stonemark.map.engine.MapLibreMap
import io.github.matteosmilz.stonemark.offline.zones.ZoneItem
import io.github.matteosmilz.stonemark.offline.zones.ZoneStatus
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap as MapController
import org.maplibre.android.maps.Style

data class ZoneFocus(val zoneId: String, val request: Int, val bounds: LatLngBounds? = null)

@Composable
fun ZonesMap(
    style: Style.Builder,
    zones: List<ZoneItem>,
    home: LatLngBounds?,
    modifier: Modifier = Modifier,
    selected: String? = null,
    focus: ZoneFocus? = null,
    zoomToZone: Boolean = false,
    onZoneClick: ((String?) -> Unit)? = null,
) {
    var map by remember { mutableStateOf<MapController?>(null) }
    var framedOn by remember { mutableStateOf<LatLngBounds?>(null) }
    var visible by remember { mutableStateOf(false) }
    val colors = ZoneStatus.entries.associateWith { statusColor(it).toArgb() }
    val halo = MaterialTheme.colorScheme.surface.toArgb()
    val currentZones by rememberUpdatedState(zones)
    val click by rememberUpdatedState(onZoneClick)

    LaunchedEffect(map, zones, selected) {
        map?.let { ZoneOverlay.show(it, zones, colors, halo, selected) }
    }
    LaunchedEffect(map, home) {
        val current = map ?: return@LaunchedEffect
        if (home == null || home == framedOn) return@LaunchedEffect
        val update = CameraUpdateFactory.newLatLngBounds(home, ZoneOverlay.PADDING_PX)
        if (framedOn == null) current.moveCamera(update) else current.animateCamera(update)
        framedOn = home
        current.getStyle { visible = true }
    }
    LaunchedEffect(map, focus) {
        val current = map ?: return@LaunchedEffect
        val request = focus ?: return@LaunchedEffect
        val target =
            request.bounds ?: zones.find { it.id == request.zoneId }?.let(ZoneOverlay::bounds) ?: return@LaunchedEffect
        current.animateCamera(CameraUpdateFactory.newLatLngBounds(target, ZoneOverlay.PADDING_PX))
    }

    Box(modifier) {
        MapLibreMap(
            style = style,
            initialCamera = ITALY,
            modifier = Modifier.fillMaxSize(),
            textureMode = true,
            onMapReady = { ready ->
                ready.uiSettings.isRotateGesturesEnabled = false
                ready.uiSettings.isTiltGesturesEnabled = false
                ready.addOnMapClickListener { point ->
                    val screen = ready.projection.toScreenLocation(point)
                    val id = ready.queryRenderedFeatures(screen, ZoneOverlay.FILL)
                        .minByOrNull { it.getNumberProperty("area")?.toDouble() ?: Double.MAX_VALUE }
                        ?.getStringProperty("id")
                    if (zoomToZone && id != null) {
                        currentZones.find { it.id == id }?.let(ZoneOverlay::bounds)?.let { bounds ->
                            ready.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, ZoneOverlay.PADDING_PX))
                        }
                    }
                    click?.invoke(id)
                    true
                }
                map = ready
            },
        )
        AnimatedVisibility(visible = !visible, enter = EnterTransition.None, exit = fadeOut(tween(COVER_FADE_MS))) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
        }
    }
}

private const val COVER_FADE_MS = 250

private val ITALY = CameraPosition.Builder().target(LatLng(42.5, 12.5)).zoom(4.5).build()
