package io.github.matteosmilz.stonemark.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import io.github.matteosmilz.stonemark.BuildConfig
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.Style

@Composable
fun MapLibreMap(
    style: Style.Builder,
    initialCamera: CameraPosition,
    modifier: Modifier = Modifier,
) {
    val mapView = rememberMapViewWithLifecycle()

    LaunchedEffect(mapView, style) {
        mapView.getMapAsync { map ->
            map.setStyle(style)
            map.cameraPosition = initialCamera
            if (BuildConfig.PERFORMANCE_TEST) {
                FpsMonitor.attach(map)
            }
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}
