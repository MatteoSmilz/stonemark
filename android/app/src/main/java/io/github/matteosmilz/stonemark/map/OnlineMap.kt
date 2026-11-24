package io.github.matteosmilz.stonemark.map

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import kotlin.coroutines.cancellation.CancellationException
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng

@Composable
fun OnlineMap(catalogUrl: String, modifier: Modifier = Modifier) {
    val state by produceState<OnlineState>(OnlineState.Loading, catalogUrl) {
        value = try {
            val client = CatalogClient(catalogUrl)
            val catalog = client.fetch()
            OnlineState.Ready(catalog, MapSources.online(client, catalog))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Catalogo non disponibile da $catalogUrl", error)
            OnlineState.Failed(error.message ?: error.javaClass.simpleName)
        }
    }

    when (val current = state) {
        OnlineState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Carico il catalogo…")
        }
        is OnlineState.Ready -> ReadyMap(current, modifier)
        is OnlineState.Failed -> Box(modifier.fillMaxSize()) {
            LocalMap(TestAreas.CURRENT)
            Text(
                "Mappa online non disponibile (${current.reason}): area di prova locale",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(8.dp),
            )
        }
    }
}

@Composable
private fun ReadyMap(state: OnlineState.Ready, modifier: Modifier) {
    val context = LocalContext.current
    val style = remember(state) { MapStyle.base(context, state.sources) }
    val camera = remember(state) { startCamera(state.catalog) }
    MapLibreMap(style = style, initialCamera = camera, modifier = modifier.fillMaxSize())
}

private fun startCamera(catalog: Catalog): CameraPosition {
    val zone = catalog.zones.firstOrNull()
    val (target, zoom) = if (zone != null) {
        val (west, south, east, north) = zone.bounds
        LatLng((south + north) / 2, (west + east) / 2) to ZONE_ZOOM
    } else {
        LatLng(42.5, 12.5) to ITALY_ZOOM
    }
    return CameraPosition.Builder().target(target).zoom(zoom).build()
}

private sealed interface OnlineState {
    data object Loading : OnlineState
    data class Ready(val catalog: Catalog, val sources: MapSources) : OnlineState
    data class Failed(val reason: String) : OnlineState
}

private const val TAG = "StonemarkOnline"
private const val ZONE_ZOOM = 9.0
private const val ITALY_ZOOM = 5.5
