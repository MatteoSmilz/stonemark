package io.github.matteosmilz.stonemark.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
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
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}
