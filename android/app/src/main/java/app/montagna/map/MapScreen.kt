package app.montagna.map

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng

private const val DEMO_STYLE_URI = "https://demotiles.maplibre.org/style.json"

private val ITALY = CameraPosition.Builder()
    .target(LatLng(42.5, 12.5))
    .zoom(4.5)
    .build()

@Composable
fun MapScreen(modifier: Modifier = Modifier) {
    MapLibreMap(
        styleUri = DEMO_STYLE_URI,
        initialCamera = ITALY,
        modifier = modifier.fillMaxSize(),
    )
}
