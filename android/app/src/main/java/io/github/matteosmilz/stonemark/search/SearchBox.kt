package io.github.matteosmilz.stonemark.search

import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import uniffi.stonemark_ffi.SearchHit
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
fun SearchBox(service: SearchService, map: MapController?, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<SearchHit>()) }
    val focus = LocalFocusManager.current

    LaunchedEffect(text, map) {
        val current = map ?: return@LaunchedEffect
        if (text.isBlank()) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(TYPING_PAUSE_MS)
        val center = current.cameraPosition.target ?: return@LaunchedEffect
        results = service.search(text, center, current.projection.visibleRegion.latLngBounds)
    }

    Column(modifier.padding(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Cerca un luogo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface),
        )
        if (results.isNotEmpty()) {
            val center = map?.cameraPosition?.target
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = RESULTS_MAX_HEIGHT.dp).background(MaterialTheme.colorScheme.surface),
            ) {
                items(results) { hit ->
                    ResultRow(hit, center) {
                        map?.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(LatLng(hit.lat, hit.lon), SearchService.zoomFor(hit)),
                        )
                        text = ""
                        results = emptyList()
                        focus.clearFocus()
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun ResultRow(hit: SearchHit, center: LatLng?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(hit.name, style = MaterialTheme.typography.bodyLarge)
        val details = listOfNotNull(
            hit.featureClass,
            hit.ele?.let { "$it m" },
            center?.let { "%.1f km".format(distanceKm(it, hit)) },
            if (hit.similar > 0u) "+${hit.similar} con lo stesso nome" else null,
        )
        Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
    }
}

private fun distanceKm(from: LatLng, hit: SearchHit): Float {
    val result = FloatArray(1)
    Location.distanceBetween(from.latitude, from.longitude, hit.lat, hit.lon, result)
    return result[0] / 1000f
}

private const val TYPING_PAUSE_MS = 200L
private const val RESULTS_MAX_HEIGHT = 360
