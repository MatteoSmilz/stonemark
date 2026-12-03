package io.github.matteosmilz.stonemark.map.engine

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import io.github.matteosmilz.stonemark.map.local.MapBenchmark
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.Style
import org.maplibre.android.maps.MapLibreMap as MapController

@Composable
fun MapLibreMap(
    style: Style.Builder,
    initialCamera: CameraPosition,
    modifier: Modifier = Modifier,
    runBenchmark: Boolean = false,
    textureMode: Boolean = false,
    onMapReady: (MapController) -> Unit = {},
    onCameraChange: (CameraPosition) -> Unit = {},
) {
    val mapView = rememberMapViewWithLifecycle(textureMode)

    LaunchedEffect(mapView, style) {
        mapView.getMapAsync { map ->
            map.setStyle(style) {
                if (runBenchmark) {
                    Handler(Looper.getMainLooper()).postDelayed({ MapBenchmark.run(mapView, map) }, BENCHMARK_DELAY_MS)
                }
            }
            map.cameraPosition = initialCamera
            map.prefetchZoomDelta = PREFETCH_ZOOM_DELTA
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isCompassEnabled = false
            map.addOnCameraMoveListener { onCameraChange(map.cameraPosition) }
            onCameraChange(map.cameraPosition)
            onMapReady(map)
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private const val BENCHMARK_DELAY_MS = 5_000L
private const val PREFETCH_ZOOM_DELTA = 2
