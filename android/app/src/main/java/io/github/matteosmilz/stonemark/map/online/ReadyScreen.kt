package io.github.matteosmilz.stonemark.map.online

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.location.Follow
import io.github.matteosmilz.stonemark.location.LocationAccess
import io.github.matteosmilz.stonemark.location.LocationTracking
import io.github.matteosmilz.stonemark.location.LocationUpdates
import io.github.matteosmilz.stonemark.location.rememberLocationAccess
import io.github.matteosmilz.stonemark.map.details.Place
import io.github.matteosmilz.stonemark.map.details.PlaceFinder
import io.github.matteosmilz.stonemark.map.details.PlacePanel
import io.github.matteosmilz.stonemark.map.layers.MapLayers
import io.github.matteosmilz.stonemark.map.screen.CompassButton
import io.github.matteosmilz.stonemark.map.screen.LayersSheet
import io.github.matteosmilz.stonemark.map.screen.LocationButton
import io.github.matteosmilz.stonemark.map.screen.MapButton
import io.github.matteosmilz.stonemark.map.screen.MapOverlay
import io.github.matteosmilz.stonemark.map.screen.SearchBar
import io.github.matteosmilz.stonemark.map.screen.isRotated
import io.github.matteosmilz.stonemark.search.SearchBox
import io.github.matteosmilz.stonemark.search.SearchMarker
import io.github.matteosmilz.stonemark.search.SearchService
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
internal fun ReadyScreen(
    state: OnlineState.Ready,
    session: MapSession,
    camera: CameraPosition?,
    modifier: Modifier,
    onOpenOfflineMaps: () -> Unit,
) {
    val context = LocalContext.current
    var map by remember(state) { mutableStateOf<MapController?>(null) }
    var cameraNow by remember { mutableStateOf<CameraPosition?>(null) }
    var searching by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var layers by remember { mutableStateOf(MapLayers.load(context)) }
    var follow by remember { mutableStateOf(Follow.Off) }
    var place by remember { mutableStateOf<Place?>(null) }
    val locationColor = StonemarkTheme.colors.location.toArgb()
    val markerColor = MaterialTheme.colorScheme.tertiary.toArgb()
    val markerHalo = MaterialTheme.colorScheme.surface.toArgb()
    val tapRadius = with(LocalDensity.current) { TAP_RADIUS.toPx() }
    val location = rememberLocationAccess(onGranted = { follow = Follow.Position })
    val service = remember(state) { SearchService(context, state.client, state.catalog, offline = state.saved) }

    LaunchedEffect(map, location.granted, follow) {
        val current = map ?: return@LaunchedEffect
        if (!location.granted) return@LaunchedEffect
        LocationTracking.enable(context, current, locationColor, onDismissed = { follow = Follow.Off })
        LocationTracking.follow(current, follow)
    }
    LocationUpdates(map, location.granted)
    LaunchedEffect(map, layers) {
        map?.let(layers::applyTo)
    }

    DisposableEffect(map) {
        val current = map ?: return@DisposableEffect onDispose {}
        val click = MapController.OnMapClickListener { point ->
            val found = PlaceFinder.at(current, point, tapRadius)
            val wasOpen = place != null
            place = found
            found != null || wasOpen
        }
        val longClick = MapController.OnMapLongClickListener { point ->
            place = Place.point(point)
            true
        }
        current.addOnMapClickListener(click)
        current.addOnMapLongClickListener(longClick)
        onDispose {
            current.removeOnMapClickListener(click)
            current.removeOnMapLongClickListener(longClick)
        }
    }

    LaunchedEffect(place, map) {
        val current = map ?: return@LaunchedEffect
        val shown = place
        if (shown == null) {
            SearchMarker.clear(current)
        } else {
            SearchMarker.show(current, shown.position.latitude, shown.position.longitude, shown.name, markerColor, markerHalo)
        }
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state) {
        if (!state.needsUpdate) return@LaunchedEffect
        val preferences = context.getSharedPreferences(UPDATE_PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getString(NOTIFIED_VERSION, null) == state.latest.version) return@LaunchedEffect
        preferences.edit().putString(NOTIFIED_VERSION, state.latest.version).apply()
        val result = snackbar.showSnackbar(
            message = "C'è una mappa più recente per le tue zone",
            actionLabel = "Vedi",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) onOpenOfflineMaps()
    }

    LaunchedEffect(place, map) {
        val current = map ?: return@LaunchedEffect
        val shown = place?.takeIf { it.incomplete } ?: return@LaunchedEffect
        repeat(DETAIL_ATTEMPTS) {
            PlaceFinder.details(current, shown)?.let {
                place = it
                return@LaunchedEffect
            }
            delay(DETAIL_WAIT_MS)
        }
    }

    Box(modifier.fillMaxSize()) {
        ReadyMap(
            state = state,
            camera = session.camera ?: camera,
            onMapReady = { map = it },
            onCameraChange = {
                cameraNow = it
                session.camera = it
            },
        )
        MapOverlay(
            camera = cameraNow,
            attribution = state.catalog.attribution,
            buttons = {
                MapButtons(
                    bearing = cameraNow?.bearing ?: 0.0,
                    follow = follow,
                    location = location,
                    updateAvailable = state.needsUpdate,
                    onNorth = { map?.animateCamera(CameraUpdateFactory.bearingTo(0.0)) },
                    onLayers = { showLayers = true },
                    onFollow = { follow = follow.next() },
                )
            },
        ) {
            if (searching) {
                SearchBox(service, map, onPick = { place = Place.from(it) }, onClose = { searching = false })
            } else {
                SearchBar(onClick = {
                    place = null
                    map?.let(SearchMarker::clear)
                    searching = true
                })
            }
            if (state.saved) {
                Banner(
                    "Senza rete: catalogo salvato del ${state.catalog.version}",
                    MaterialTheme.colorScheme.secondaryContainer,
                )
            }
        }
        place?.let { shown ->
            PlacePanel(
                place = shown,
                map = map,
                service = service,
                onClose = { place = null },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
    }

    if (showLayers) {
        LayersSheet(
            layers = layers,
            onChange = {
                layers = it
                MapLayers.save(context, it)
            },
            onDismiss = { showLayers = false },
            onOpenOfflineMaps = {
                showLayers = false
                onOpenOfflineMaps()
            },
            updateAvailable = state.needsUpdate,
        )
    }
    BackHandler(enabled = searching) { searching = false }
    BackHandler(enabled = place != null) { place = null }
}

@Composable
private fun ColumnScope.MapButtons(
    bearing: Double,
    follow: Follow,
    location: LocationAccess,
    updateAvailable: Boolean,
    onNorth: () -> Unit,
    onLayers: () -> Unit,
    onFollow: () -> Unit,
) {
    if (isRotated(bearing) && follow != Follow.Heading) {
        CompassButton(bearing, onClick = onNorth)
    }
    MapButton(
        onClick = onLayers,
        description = if (updateAvailable) "Livelli, aggiornamento delle mappe disponibile" else "Livelli",
        badge = updateAvailable,
    ) {
        Icon(
            painterResource(R.drawable.ic_layers),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
    LocationButton(follow, onClick = {
        if (location.granted) onFollow() else location.request()
    })
}

@Composable
internal fun Banner(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .fillMaxWidth()
            .background(color, MaterialTheme.shapes.small)
            .padding(Spacing.s),
    )
}

private const val UPDATE_PREFERENCES = "updates"
private const val NOTIFIED_VERSION = "notified_version"
private val TAP_RADIUS = 22.dp
private const val DETAIL_ATTEMPTS = 8
private const val DETAIL_WAIT_MS = 250L
