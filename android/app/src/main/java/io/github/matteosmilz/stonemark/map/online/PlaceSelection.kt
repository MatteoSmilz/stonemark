package io.github.matteosmilz.stonemark.map.online

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.map.details.Place
import io.github.matteosmilz.stonemark.map.details.PlaceFinder
import io.github.matteosmilz.stonemark.search.SearchMarker
import kotlinx.coroutines.delay
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
internal fun PlaceSelection(map: MapController?, place: Place?, onPlace: (Place?) -> Unit) {
    val tapRadius = with(LocalDensity.current) { TAP_RADIUS.toPx() }
    val markerColor = MaterialTheme.colorScheme.tertiary.toArgb()
    val markerHalo = MaterialTheme.colorScheme.surface.toArgb()
    val open by rememberUpdatedState(place)
    val update by rememberUpdatedState(onPlace)

    DisposableEffect(map) {
        val current = map ?: return@DisposableEffect onDispose {}
        val click = MapController.OnMapClickListener { point ->
            val found = PlaceFinder.at(current, point, tapRadius)
            val wasOpen = open != null
            update(found)
            found != null || wasOpen
        }
        val longClick = MapController.OnMapLongClickListener { point ->
            update(Place.point(point))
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
            SearchMarker.show(
                current,
                shown.position.latitude,
                shown.position.longitude,
                shown.name,
                markerColor,
                markerHalo,
            )
        }
    }

    LaunchedEffect(place, map) {
        val current = map ?: return@LaunchedEffect
        val shown = place?.takeIf { it.incomplete } ?: return@LaunchedEffect
        repeat(DETAIL_ATTEMPTS) {
            PlaceFinder.details(current, shown)?.let {
                update(it)
                return@LaunchedEffect
            }
            delay(DETAIL_WAIT_MS)
        }
    }
}

private val TAP_RADIUS = 22.dp
private const val DETAIL_ATTEMPTS = 8
private const val DETAIL_WAIT_MS = 250L
