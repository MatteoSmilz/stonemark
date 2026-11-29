package io.github.matteosmilz.stonemark.map

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.offline.Overview
import io.github.matteosmilz.stonemark.offline.ZoneDownloader
import io.github.matteosmilz.stonemark.offline.ZoneUpdater
import io.github.matteosmilz.stonemark.util.findActivity
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
internal fun ReadyMap(
    state: OnlineState.Ready,
    source: MapSource.Online,
    camera: CameraPosition?,
    onMapReady: (MapController) -> Unit,
    onCameraChange: (CameraPosition) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(state, source) {
        if (state.saved) return@LaunchedEffect
        Overview.ensure(context, state.client, state.catalog)
        val zoneId = source.downloadZone
        if (zoneId != null) {
            val zone = state.catalog.zones.find { it.id == zoneId }
            if (zone == null) {
                Log.e(ZoneDownloader.TAG, "Zona $zoneId non presente nel catalogo")
            } else {
                ZoneDownloader.download(context, state.client, state.catalog, zone)
            }
        }
        if (source.updateZones && state.catalog.version != state.latest.version) {
            if (ZoneUpdater.update(context, state.client, state.latest)) {
                Log.i(ONLINE_TAG, "Zone aggiornate alla ${state.latest.version}: ricarico la mappa")
                val activity = context.findActivity()
                if (activity == null) {
                    Log.w(ONLINE_TAG, "Nessuna attività da ricreare: riapri l'app")
                } else {
                    activity.recreate()
                }
            } else {
                Log.w(ONLINE_TAG, "Aggiornamento non completo: resta la versione ${state.catalog.version}")
            }
        }
    }
    val initialCamera = remember(state, camera) { camera ?: startCamera(state.catalog) }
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
