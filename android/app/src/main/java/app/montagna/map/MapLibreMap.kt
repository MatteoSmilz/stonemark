package app.montagna.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.Style

@Composable
fun MapLibreMap(
    styleUri: String,
    initialCamera: CameraPosition,
    modifier: Modifier = Modifier,
) {
    val mapView = rememberMapViewWithLifecycle()

    LaunchedEffect(mapView, styleUri) {
        mapView.getMapAsync { map ->
            map.setStyle(Style.Builder().fromUri(styleUri))
            map.cameraPosition = initialCamera
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}
