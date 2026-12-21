package io.github.matteosmilz.stonemark.tracking.history

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.map.engine.MapLibreMap
import io.github.matteosmilz.stonemark.tracking.ui.TrackLine
import io.github.matteosmilz.stonemark.ui.theme.Stone500
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap as MapController
import org.maplibre.android.maps.Style
import uniffi.stonemark_ffi.TrackSegment

@Composable
internal fun ActivityMap(
    style: Style.Builder,
    track: List<TrackSegment>,
    modifier: Modifier = Modifier,
    keep: LongRange? = null,
    marker: Pair<Double, Double>? = null,
) {
    val trackColor = StonemarkTheme.colors.track.toArgb()
    val removedColor = Stone500.toArgb()
    val halo = MaterialTheme.colorScheme.surface.toArgb()
    val ends = TrackLine.Ends(
        start = MaterialTheme.colorScheme.primary.toArgb(),
        finish = StonemarkTheme.colors.recording.toArgb(),
    )
    val padding = with(LocalDensity.current) { FIT_PADDING.toPx().toInt() }
    val points = remember(track) { track.flatMap { s -> s.lat.indices.map { LatLng(s.lat[it], s.lon[it]) } } }
    val initial = remember(points) {
        CameraPosition.Builder().target(points.firstOrNull() ?: LatLng(42.5, 12.5)).zoom(FALLBACK_ZOOM).build()
    }
    var map by remember { mutableStateOf<MapController?>(null) }

    MapLibreMap(
        style = style,
        initialCamera = initial,
        modifier = modifier,
        textureMode = true,
        onMapReady = { ready ->
            map = ready
            ready.getStyle { fit(ready, points, padding) }
        },
    )

    LaunchedEffect(map, track, keep) {
        val current = map ?: return@LaunchedEffect
        if (keep != null) delay(REDRAW_DELAY_MS)
        val (kept, removed) = splitTrack(track, keep)
        TrackLine.show(current, kept, trackColor, halo, ends)
        if (keep != null) TrackLine.showRemoved(current, removed, removedColor)
    }

    LaunchedEffect(map, marker) {
        val current = map ?: return@LaunchedEffect
        TrackLine.showMarker(current, marker?.first, marker?.second, trackColor, halo)
    }
}

internal fun positionAt(track: List<TrackSegment>, timeMs: Long): Pair<Double, Double>? {
    var best: Pair<Double, Double>? = null
    var bestGap = Long.MAX_VALUE
    for (segment in track) {
        val i = segment.timeMs.binarySearch(timeMs).let { if (it < 0) -it - 1 else it }
        for (k in listOf(i - 1, i)) {
            val time = segment.timeMs.getOrNull(k) ?: continue
            val gap = kotlin.math.abs(time - timeMs)
            if (gap < bestGap) {
                bestGap = gap
                best = segment.lat[k] to segment.lon[k]
            }
        }
    }
    return best
}

private fun splitTrack(track: List<TrackSegment>, keep: LongRange?): Pair<List<TrackSegment>, List<TrackSegment>> {
    if (keep == null) return track to emptyList()
    val kept = mutableListOf<TrackSegment>()
    val removed = mutableListOf<TrackSegment>()
    for (segment in track) {
        var from = 0
        while (from < segment.timeMs.size) {
            val inside = segment.timeMs[from] in keep
            var until = from
            while (until < segment.timeMs.size && (segment.timeMs[until] in keep) == inside) until++
            val end = minOf(until + 1, segment.timeMs.size)
            val part =
                TrackSegment(
                    segment.lat.subList(from, end),
                    segment.lon.subList(from, end),
                    segment.timeMs.subList(from, end),
                )
            if (inside) kept.add(part) else removed.add(part)
            from = until
        }
    }
    return kept to removed
}

private fun fit(map: MapController, points: List<LatLng>, padding: Int) {
    when {
        points.isEmpty() -> Unit

        points.distinct().size == 1 -> map.moveCamera(CameraUpdateFactory.newLatLngZoom(points[0], SINGLE_POINT_ZOOM))

        else -> map.moveCamera(
            CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(points).build(), padding),
        )
    }
}

private val FIT_PADDING = 40.dp
private const val FALLBACK_ZOOM = 13.0
private const val SINGLE_POINT_ZOOM = 15.0
private const val REDRAW_DELAY_MS = 120L
