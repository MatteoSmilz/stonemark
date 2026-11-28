package io.github.matteosmilz.stonemark.search

import android.location.Location
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.components.SEARCH_PLACEHOLDER
import io.github.matteosmilz.stonemark.ui.components.SearchShell
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import uniffi.stonemark_ffi.SearchHit
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
fun SearchBox(service: SearchService, map: MapController?, modifier: Modifier = Modifier, onClose: () -> Unit = {}) {
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<SearchHit>()) }
    var shown by remember { mutableStateOf(emptyList<SearchHit>()) }
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    if (results.isNotEmpty()) shown = results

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

    SearchShell(
        modifier,
        below = {
            AnimatedVisibility(
                visible = results.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val center = map?.cameraPosition?.target
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = RESULTS_MAX_HEIGHT.dp)) {
                        itemsIndexed(shown) { index, hit ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ResultRow(hit, center) {
                                map?.animateCamera(
                                    CameraUpdateFactory.newLatLngZoom(LatLng(hit.lat, hit.lon), SearchService.zoomFor(hit)),
                                )
                                text = ""
                                results = emptyList()
                                focus.clearFocus()
                                onClose()
                            }
                        }
                    }
                }
            }
        },
    ) {
        SearchField(text, onChange = { text = it }, modifier = Modifier.weight(1f).focusRequester(focusRequester))
    }
}

@Composable
private fun SearchField(text: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = text,
        onValueChange = onChange,
        singleLine = true,
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier,
        decorationBox = { field ->
            Box {
                if (text.isEmpty()) {
                    Text(SEARCH_PLACEHOLDER, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                field()
            }
        },
    )
}

@Composable
private fun ResultRow(hit: SearchHit, center: LatLng?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.m, vertical = Spacing.s)) {
        Text(hit.name, style = MaterialTheme.typography.bodyLarge)
        val details = listOfNotNull(
            hit.featureClass,
            hit.ele?.let { "$it m" },
            center?.let { "%.1f km".format(distanceKm(it, hit)) },
            if (hit.similar > 0u) "+${hit.similar} con lo stesso nome" else null,
        )
        Text(
            details.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun distanceKm(from: LatLng, hit: SearchHit): Float {
    val result = FloatArray(1)
    Location.distanceBetween(from.latitude, from.longitude, hit.lat, hit.lon, result)
    return result[0] / 1000f
}

private const val TYPING_PAUSE_MS = 200L
private const val RESULTS_MAX_HEIGHT = 360
