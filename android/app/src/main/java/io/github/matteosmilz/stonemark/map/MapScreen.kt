package io.github.matteosmilz.stonemark.map

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng

private const val TEST_AREA = "gran-paradiso"

private val GRAN_PARADISO = CameraPosition.Builder()
    .target(LatLng(45.52, 7.27))
    .zoom(11.0)
    .build()

@Composable
fun MapScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val style = remember {
        MapStyle.base(context, OfflineMaps.areaFiles(context, TEST_AREA))
    }
    MapLibreMap(
        style = style,
        initialCamera = GRAN_PARADISO,
        modifier = modifier.fillMaxSize(),
    )
}
