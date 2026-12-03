package io.github.matteosmilz.stonemark.map.online

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.map.engine.MapLibreMap
import io.github.matteosmilz.stonemark.offline.download.Overview
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
internal fun ReadyMap(
    state: OnlineState.Ready,
    camera: CameraPosition?,
    onMapReady: (MapController) -> Unit,
    onCameraChange: (CameraPosition) -> Unit,
) {
    val initialCamera = remember(state) { camera ?: startCamera(state.catalog) }
    MapLibreMap(
        style = state.style,
        initialCamera = initialCamera,
        modifier = Modifier.fillMaxSize(),
        onMapReady = onMapReady,
        onCameraChange = onCameraChange,
    )
}

private fun startCamera(catalog: Catalog): CameraPosition {
    val zone = catalog.zones.firstOrNull { it.kind != Overview.KIND }
    val (target, zoom) = if (zone != null) {
        val (west, south, east, north) = zone.bounds
        LatLng((south + north) / 2, (west + east) / 2) to ZONE_ZOOM
    } else {
        LatLng(42.5, 12.5) to ITALY_ZOOM
    }
    return CameraPosition.Builder().target(target).zoom(zoom).build()
}

private const val ZONE_ZOOM = 9.0
private const val ITALY_ZOOM = 5.5
