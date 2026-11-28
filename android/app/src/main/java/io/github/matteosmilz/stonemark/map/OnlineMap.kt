package io.github.matteosmilz.stonemark.map

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.matteosmilz.stonemark.BuildConfig
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.CatalogStore
import io.github.matteosmilz.stonemark.location.Follow
import io.github.matteosmilz.stonemark.location.LocationSource
import io.github.matteosmilz.stonemark.location.LocationTracking
import io.github.matteosmilz.stonemark.location.rememberLocationAccess
import io.github.matteosmilz.stonemark.map.screen.CompassButton
import io.github.matteosmilz.stonemark.map.screen.LocationButton
import io.github.matteosmilz.stonemark.map.screen.MapOverlay
import io.github.matteosmilz.stonemark.map.screen.SearchBar
import io.github.matteosmilz.stonemark.map.screen.isRotated
import io.github.matteosmilz.stonemark.offline.OfflineFiles
import io.github.matteosmilz.stonemark.offline.ZoneDownloader
import io.github.matteosmilz.stonemark.offline.ZoneUpdater
import io.github.matteosmilz.stonemark.search.SearchBox
import io.github.matteosmilz.stonemark.search.SearchService
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import kotlin.coroutines.cancellation.CancellationException
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import uniffi.stonemark_ffi.chooseMapVersion
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
fun OnlineMap(source: MapSource.Online, modifier: Modifier = Modifier, camera: CameraPosition? = null) {
    val context = LocalContext.current
    val state by produceState<OnlineState>(OnlineState.Loading, source) {
        value = try {
            val client = CatalogClient(source.catalogUrl)
            val store = CatalogStore(context)
            val (latest, saved) = try {
                val text = client.fetchText()
                val catalog = CatalogClient.parse(text)
                store.save(text, catalog.version)
                catalog to false
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val text = store.loadLatest() ?: throw error
                Log.w(TAG, "Catalogo non raggiungibile, uso quello salvato", error)
                CatalogClient.parse(text) to true
            }
            val choice = chooseMapVersion(
                ZoneDownloader.offlineRoot(context).absolutePath,
                latest.version,
                latest.versions,
            )
            val catalog = if (choice.version == latest.version) {
                latest
            } else {
                store.load(choice.version)?.let(CatalogClient::parse) ?: latest
            }
            Log.i(
                TAG,
                "Versione in uso ${catalog.version}" +
                    (if (choice.needsUpdate) ", zone da aggiornare alla ${latest.version}" else "") +
                    (if (!choice.availableOnline) ", non più pubblicata" else ""),
            )
            ZoneUpdater.cleanup(context, inUse = catalog.version, latest = latest.version)
            OfflineFiles.install(context, client, catalog)
            val (styleUrl, style) = MapStyle.inFile(context, MapSources.online(client, catalog))
            OnlineState.Ready(catalog, latest, client, styleUrl, style, saved)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Catalogo non disponibile da ${source.catalogUrl}", error)
            OnlineState.Failed(error.message ?: error.javaClass.simpleName)
        }
    }

    when (val current = state) {
        OnlineState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Carico il catalogo…")
        }
        is OnlineState.Ready -> Box(modifier.fillMaxSize()) {
            var map by remember { mutableStateOf<MapController?>(null) }
            var cameraNow by remember { mutableStateOf<CameraPosition?>(null) }
            var searching by remember { mutableStateOf(false) }
            var follow by remember { mutableStateOf(Follow.Off) }
            val locationColor = StonemarkTheme.colors.location.toArgb()
            val location = rememberLocationAccess(onGranted = { follow = Follow.Position })
            LaunchedEffect(map, location.granted, follow) {
                val current = map ?: return@LaunchedEffect
                if (!location.granted) return@LaunchedEffect
                LocationTracking.enable(context, current, locationColor, onDismissed = { follow = Follow.Off })
                LocationTracking.follow(current, follow)
            }
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            DisposableEffect(map, location.granted) {
                val current = map
                if (current == null || !location.granted) return@DisposableEffect onDispose {}
                val source = LocationSource(context) { LocationTracking.update(current, it) }
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> source.start()
                        Lifecycle.Event.ON_STOP -> source.stop()
                        else -> Unit
                    }
                }
                lifecycle.addObserver(observer)
                onDispose {
                    lifecycle.removeObserver(observer)
                    source.stop()
                }
            }
            val service = remember(current) {
                SearchService(context, current.client, current.catalog, offline = current.saved)
            }
            ReadyMap(current, source, camera, onMapReady = { map = it }, onCameraChange = { cameraNow = it })
            MapOverlay(
                camera = cameraNow,
                attribution = current.catalog.attribution,
                buttons = {
                    val bearing = cameraNow?.bearing ?: 0.0
                    if (isRotated(bearing) && follow != Follow.Heading) {
                        CompassButton(bearing, onClick = { map?.animateCamera(CameraUpdateFactory.bearingTo(0.0)) })
                    }
                    LocationButton(follow, onClick = {
                        if (location.granted) follow = follow.next() else location.request()
                    })
                },
            ) {
                if (searching) {
                    SearchBox(service, map, onClose = { searching = false })
                } else {
                    SearchBar(onClick = { searching = true })
                }
                if (current.saved) {
                    Banner(
                        "Senza rete: catalogo salvato del ${current.catalog.version}",
                        MaterialTheme.colorScheme.secondaryContainer,
                    )
                }
            }
            BackHandler(enabled = searching) { searching = false }
        }
        is OnlineState.Failed -> Box(modifier.fillMaxSize()) {
            LocalMap(TestAreas.CURRENT, camera = camera)
            Column(Modifier.statusBarsPadding()) {
                Banner(
                    "Mappa online non disponibile (${current.reason}): area di prova locale",
                    MaterialTheme.colorScheme.errorContainer,
                )
            }
        }
    }
}

@Composable
private fun ReadyMap(
    state: OnlineState.Ready,
    source: MapSource.Online,
    camera: CameraPosition?,
    onMapReady: (MapController) -> Unit,
    onCameraChange: (CameraPosition) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(state, source) {
        if (state.saved) return@LaunchedEffect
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
                Log.i(TAG, "Zone aggiornate alla ${state.latest.version}: ricarico la mappa")
                val activity = context.findActivity()
                if (activity == null) {
                    Log.w(TAG, "Nessuna attività da ricreare: riapri l'app")
                } else {
                    activity.recreate()
                }
            } else {
                Log.w(TAG, "Aggiornamento non completo: resta la versione ${state.catalog.version}")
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

@Composable
private fun Banner(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .fillMaxWidth()
            .background(color)
            .padding(8.dp),
    )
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
    data class Ready(
        val catalog: Catalog,
        val latest: Catalog,
        val client: CatalogClient,
        val styleUrl: String,
        val style: Style.Builder,
        val saved: Boolean,
    ) : OnlineState
    data class Failed(val reason: String) : OnlineState
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val TAG = "StonemarkOnline"
private const val ZONE_ZOOM = 9.0
private const val ITALY_ZOOM = 5.5
