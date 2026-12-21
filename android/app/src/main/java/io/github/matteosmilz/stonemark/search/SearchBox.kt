package io.github.matteosmilz.stonemark.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.components.SEARCH_PLACEHOLDER
import io.github.matteosmilz.stonemark.ui.components.SearchShell
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap as MapController
import uniffi.stonemark_ffi.SearchHit

private data class Shown(val results: SearchResults, val origin: LatLng?, val fromYou: Boolean)

private class LastShown {
    var value: Shown? = null
}

@Composable
fun SearchBox(
    service: SearchService,
    map: MapController?,
    modifier: Modifier = Modifier,
    onPick: (SearchHit) -> Unit = {},
    onClose: () -> Unit = {},
) {
    var text by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf<Shown?>(null) }
    val last = remember { LastShown() }
    shown?.let { last.value = it }
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val markerColor = MaterialTheme.colorScheme.tertiary.toArgb()
    val halo = MaterialTheme.colorScheme.surface.toArgb()

    LaunchedEffect(text, map) {
        val current = map ?: return@LaunchedEffect
        if (text.trim().length < MIN_LETTERS) {
            shown = null
            return@LaunchedEffect
        }
        delay(TYPING_PAUSE_MS)
        val (origin, fromYou) = origin(current)
        shown = Shown(service.searchLocal(text, origin), origin, fromYou)
        shown = Shown(service.search(text, origin), origin, fromYou)
    }

    SearchShell(
        modifier,
        below = {
            AnimatedVisibility(
                visible = shown != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val content = last.value ?: return@AnimatedVisibility
                val hits = content.results.hits
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = RESULTS_MAX_HEIGHT.dp)) {
                        if (hits.isEmpty()) item { NoResults() }
                        itemsIndexed(hits, key = { _, hit -> hit.osm }) { index, hit ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ResultRow(hit, content.origin) {
                                map?.animateCamera(
                                    CameraUpdateFactory.newLatLngZoom(
                                        LatLng(hit.lat, hit.lon),
                                        SearchService.zoomFor(hit),
                                    ),
                                    object : MapController.CancelableCallback {
                                        override fun onFinish() = onPick(hit)
                                        override fun onCancel() = onPick(hit)
                                    },
                                )
                                text = ""
                                shown = null
                                focus.clearFocus()
                                onClose()
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ScopeLine(content.results.scope, service.areaName, content.fromYou, hits.isNotEmpty())
                }
            }
        },
    ) {
        SearchField(text, onChange = { text = it }, modifier = Modifier.weight(1f).focusRequester(focusRequester))
    }
}

private fun origin(map: MapController): Pair<LatLng?, Boolean> {
    val component = map.locationComponent
    val location = if (component.isLocationComponentActivated) component.lastKnownLocation else null
    val you = location?.let { LatLng(it.latitude, it.longitude) }
    if (you != null && map.projection.visibleRegion.latLngBounds.contains(you)) return you to true
    return map.cameraPosition.target to false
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

private const val MIN_LETTERS = 2
private const val TYPING_PAUSE_MS = 250L
private const val RESULTS_MAX_HEIGHT = 360
