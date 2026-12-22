package io.github.matteosmilz.stonemark.map.online

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.location.Follow
import io.github.matteosmilz.stonemark.location.LocationTracking
import io.github.matteosmilz.stonemark.location.LocationUpdates
import io.github.matteosmilz.stonemark.location.rememberLocationAccess
import io.github.matteosmilz.stonemark.map.details.Place
import io.github.matteosmilz.stonemark.map.details.PlacePanel
import io.github.matteosmilz.stonemark.map.layers.MapLayers
import io.github.matteosmilz.stonemark.map.screen.LayersSheet
import io.github.matteosmilz.stonemark.map.screen.MapOverlay
import io.github.matteosmilz.stonemark.map.screen.SearchBar
import io.github.matteosmilz.stonemark.search.SearchBox
import io.github.matteosmilz.stonemark.search.SearchMarker
import io.github.matteosmilz.stonemark.search.SearchService
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.tracking.record.RecordingBadge
import io.github.matteosmilz.stonemark.tracking.record.RecordingPanel
import io.github.matteosmilz.stonemark.tracking.ui.TrackLine
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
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
    onActivityFinished: (Long) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var map by remember(state) { mutableStateOf<MapController?>(null) }
    var cameraNow by remember { mutableStateOf<CameraPosition?>(null) }
    var searching by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var layers by remember { mutableStateOf(MapLayers.load(context)) }
    var follow by remember { mutableStateOf(Follow.Off) }
    var place by remember { mutableStateOf<Place?>(null) }
    val recording by Recording.state.collectAsState()
    val gps by Recording.gps.collectAsState()
    val active = recording as? RecordingState.Active
    var panelHeight by remember { mutableStateOf(0.dp) }
    val bottomSpace = if (active != null) panelHeight else 0.dp
    val locationColor = StonemarkTheme.colors.location.toArgb()
    val trackColor = StonemarkTheme.colors.track.toArgb()
    val halo = MaterialTheme.colorScheme.surface.toArgb()
    val location = rememberLocationAccess(onGranted = { follow = Follow.Position })
    val service = remember(state) { SearchService(context, state.client, state.catalog, offline = state.saved) }
    val snackbar = remember { SnackbarHostState() }
    val starter = rememberRecordingStarter(location, snackbar, onStarted = { follow = Follow.Position })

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

    LaunchedEffect(map, recording) {
        val current = map ?: return@LaunchedEffect
        when (val shown = recording) {
            is RecordingState.Active -> TrackLine.show(current, shown.summary.track, trackColor, halo)
            RecordingState.Idle -> TrackLine.clear(current)
        }
    }

    LaunchedEffect(map, bottomSpace) {
        val current = map ?: return@LaunchedEffect
        val bottom = with(density) { bottomSpace.toPx() }.toDouble()
        current.moveCamera(CameraUpdateFactory.paddingTo(0.0, 0.0, 0.0, bottom))
    }

    ReadyNotices(state, active?.gap, snackbar, onOpenOfflineMaps)
    PlaceSelection(map, place, onPlace = { place = it })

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
            modifier = if (active != null) {
                Modifier.padding(bottom = bottomSpace).consumeWindowInsets(WindowInsets.navigationBars)
            } else {
                Modifier
            },
            buttons = {
                MapButtons(
                    bearing = cameraNow?.bearing ?: 0.0,
                    follow = follow,
                    location = location,
                    updateAvailable = state.needsUpdate,
                    recording = active != null,
                    onNorth = { map?.animateCamera(CameraUpdateFactory.bearingTo(0.0)) },
                    onLayers = { showLayers = true },
                    onFollow = { follow = follow.next() },
                    onRecord = starter::start,
                )
            },
        ) {
            when {
                active != null -> Box(Modifier.fillMaxWidth()) {
                    RecordingBadge(active.paused, active.summary.stats.stoppedSinceMs, gps)
                }

                searching -> SearchBox(service, map, onPick = {
                    place = Place.from(it)
                }, onClose = { searching = false })

                else -> SearchBar(onClick = {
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
        active?.let { shown ->
            RecordingPanel(
                state = shown,
                onPause = { Recording.pause(context) },
                onResume = { Recording.resume(context) },
                onFinish = { Recording.requestFinish(shown.drivingSinceMs) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { panelHeight = with(density) { it.height.toDp() } },
            )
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
        InterruptedPrompt(starter, onActivityFinished)
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp + bottomSpace),
        )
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
