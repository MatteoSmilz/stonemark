package io.github.matteosmilz.stonemark.offline.screen

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.map.engine.MapLibreMap
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.online.OnlineState
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloads
import io.github.matteosmilz.stonemark.offline.download.rememberNetworkKind
import io.github.matteosmilz.stonemark.offline.download.rememberNotificationAccess
import io.github.matteosmilz.stonemark.offline.zones.AreaBounds
import io.github.matteosmilz.stonemark.offline.zones.AreaEstimates
import io.github.matteosmilz.stonemark.offline.zones.AreaWeight
import io.github.matteosmilz.stonemark.offline.zones.DrawnArea
import io.github.matteosmilz.stonemark.offline.zones.DrawnAreas
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap as MapController
import uniffi.stonemark_ffi.AreaEstimator
import uniffi.stonemark_ffi.OfflineException

sealed interface WeightState {
    data object Idle : WeightState
    data object Computing : WeightState
    data object TooLarge : WeightState
    data class Ready(val weight: AreaWeight) : WeightState
    data class Failed(val reason: String) : WeightState
}

@Composable
fun DrawAreaScreen(session: MapSession?, onBack: () -> Unit, onDownloadStarted: () -> Unit) {
    val state = session?.state?.collectAsState()?.value as? OnlineState.Ready ?: return
    val context = LocalContext.current
    val density = LocalDensity.current
    val network = rememberNetworkKind()
    val notifications = rememberNotificationAccess()

    val estimator = remember { AreaEstimator() }
    DisposableEffect(estimator) { onDispose { estimator.close() } }

    var map by remember { mutableStateOf<MapController?>(null) }
    var frame by remember { mutableStateOf<RectF?>(null) }
    var idle by remember { mutableIntStateOf(0) }
    var area by remember { mutableStateOf<AreaBounds?>(null) }
    var name by remember { mutableStateOf("") }
    var nameEdited by remember { mutableStateOf(false) }
    var weight by remember { mutableStateOf<WeightState>(WeightState.Idle) }
    val free by produceState(0L) { value = withContext(Dispatchers.IO) { OfflineZones.storage(context).free } }

    LaunchedEffect(map, frame, idle) {
        val current = map ?: return@LaunchedEffect
        val rect = frame ?: return@LaunchedEffect
        area = boundsOf(current, rect)
        if (!nameEdited) PlaceNames.propose(current, rect)?.let { name = it }
    }
    LaunchedEffect(area) {
        val current = area ?: return@LaunchedEffect
        if (current.areaKm2 > AreaEstimates.MAX_AREA_KM2) {
            weight = WeightState.TooLarge
            return@LaunchedEffect
        }
        weight = WeightState.Computing
        delay(ESTIMATE_DELAY_MS)
        weight = try {
            WeightState.Ready(
                withContext(Dispatchers.IO) {
                    AreaEstimates.weigh(context, estimator, state.client, state.catalog, current)
                },
            )
        } catch (error: OfflineException) {
            WeightState.Failed(
                when (error) {
                    is OfflineException.Network -> "Serve la rete per calcolare il peso"
                    else -> "Calcolo non riuscito"
                },
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
        MapLibreMap(
            style = state.style,
            initialCamera = session.camera ?: ITALY,
            modifier = Modifier.fillMaxSize(),
            onMapReady = { ready ->
                ready.uiSettings.isRotateGesturesEnabled = false
                ready.uiSettings.isTiltGesturesEnabled = false
                ready.addOnCameraIdleListener { idle++ }
                map = ready
                idle++
            },
        )
        Frame(
            tooLarge = weight == WeightState.TooLarge,
            onFrame = { frame = it },
            panelHeight = with(density) { PANEL_SPACE.toPx() },
            topSpace = with(density) { TOP_SPACE.toPx() },
            margin = with(density) { FRAME_MARGIN.toPx() },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            modifier = Modifier.statusBarsPadding().padding(Spacing.m),
        ) {
            Surface(onClick = onBack, shape = MaterialTheme.shapes.medium, shadowElevation = 6.dp) {
                Box(Modifier.size(TouchTarget.field), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Indietro")
                }
            }
            Surface(shape = MaterialTheme.shapes.extraLarge, shadowElevation = 6.dp, modifier = Modifier.weight(1f)) {
                Text(
                    "Sposta la mappa per inquadrare l'area",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                )
            }
        }
        AreaPanel(
            name = name,
            onNameChange = {
                name = it
                nameEdited = true
            },
            areaKm2 = area?.areaKm2,
            weight = weight,
            free = free,
            network = network,
            onDownload = { waitForWifi ->
                val bounds = area ?: return@AreaPanel
                val ready = weight as? WeightState.Ready ?: return@AreaPanel
                notifications.request {
                    val drawn = DrawnArea(
                        id = DrawnArea.ID_PREFIX + UUID.randomUUID().toString().take(8),
                        name = name.ifBlank { "Area" },
                        boundary = bounds.geojson(),
                        bounds = bounds.bounds,
                        label = bounds.center,
                        regions = ready.weight.regions,
                        size = ready.weight.total,
                    )
                    DrawnAreas.save(context, drawn)
                    ZoneDownloads.enqueue(context, state.catalog, drawn.toZone(), waitForWifi)
                    onDownloadStarted()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun Frame(tooLarge: Boolean, onFrame: (RectF) -> Unit, panelHeight: Float, topSpace: Float, margin: Float) {
    val border = if (tooLarge) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val rect = RectF(margin, topSpace, size.width - margin, size.height - panelHeight)
        onFrame(rect)
        val shade = Color.Black.copy(alpha = SHADE_ALPHA)
        drawRect(shade, Offset.Zero, Size(size.width, rect.top))
        drawRect(shade, Offset(0f, rect.bottom), Size(size.width, size.height - rect.bottom))
        drawRect(shade, Offset(0f, rect.top), Size(rect.left, rect.height()))
        drawRect(shade, Offset(rect.right, rect.top), Size(size.width - rect.right, rect.height()))
        drawRect(
            border,
            Offset(rect.left, rect.top),
            Size(rect.width(), rect.height()),
            style = Stroke(width = FRAME_STROKE.toPx()),
        )
    }
}

private fun boundsOf(map: MapController, frame: RectF): AreaBounds {
    val northWest = map.projection.fromScreenLocation(PointF(frame.left, frame.top))
    val southEast = map.projection.fromScreenLocation(PointF(frame.right, frame.bottom))
    return AreaBounds(
        west = northWest.longitude,
        south = southEast.latitude,
        east = southEast.longitude,
        north = northWest.latitude,
    )
}

private const val ESTIMATE_DELAY_MS = 500L
private const val SHADE_ALPHA = 0.25f
private val FRAME_STROKE = 2.5.dp
private val FRAME_MARGIN = 24.dp
private val TOP_SPACE = 120.dp
private val PANEL_SPACE = 300.dp
private val ITALY = CameraPosition.Builder().target(LatLng(45.9, 7.5)).zoom(9.0).build()
