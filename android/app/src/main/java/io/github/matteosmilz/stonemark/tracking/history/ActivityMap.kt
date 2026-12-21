package io.github.matteosmilz.stonemark.tracking.history

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.map.engine.MapLibreMap
import io.github.matteosmilz.stonemark.tracking.ui.TrackLine
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap as MapController
import org.maplibre.android.maps.Style
import uniffi.stonemark_ffi.TrackSegment

@Composable
internal fun ActivityMap(style: Style.Builder, track: List<TrackSegment>, modifier: Modifier = Modifier) {
    val trackColor = StonemarkTheme.colors.track.toArgb()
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
    MapLibreMap(
        style = style,
        initialCamera = initial,
        modifier = modifier,
        textureMode = true,
        onMapReady = { map ->
            TrackLine.show(map, track, trackColor, halo, ends)
            map.getStyle { fit(map, points, padding) }
        },
    )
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
