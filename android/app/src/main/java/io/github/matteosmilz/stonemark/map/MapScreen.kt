package io.github.matteosmilz.stonemark.map

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.matteosmilz.stonemark.BuildConfig
import io.github.matteosmilz.stonemark.map.engine.MapLibreMap
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.map.engine.MapSources
import io.github.matteosmilz.stonemark.map.engine.MapStyle
import io.github.matteosmilz.stonemark.map.local.OfflineMaps
import io.github.matteosmilz.stonemark.map.local.TestAreas
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.online.OnlineMap
import org.maplibre.android.camera.CameraPosition

@Composable
fun MapScreen(
    source: MapSource,
    session: MapSession?,
    modifier: Modifier = Modifier,
    camera: CameraPosition? = null,
    runBenchmark: Boolean = false,
    onOpenOfflineMaps: () -> Unit = {},
    onActivityFinished: (Long) -> Unit = {},
) {
    when {
        source is MapSource.Local -> LocalMap(source.area, modifier, camera, runBenchmark)
        session != null -> OnlineMap(session, modifier, camera, onOpenOfflineMaps, onActivityFinished)
    }
}

@Composable
fun LocalMap(
    area: TestAreas.Area,
    modifier: Modifier = Modifier,
    camera: CameraPosition? = null,
    runBenchmark: Boolean = false,
) {
    val context = LocalContext.current
    val style = remember(area) {
        MapStyle.base(context, MapSources.local(OfflineMaps.areaFiles(context, area.name)))
    }
    val initialCamera = remember(area, camera) {
        camera ?: CameraPosition.Builder()
            .target(area.center)
            .zoom(if (BuildConfig.PERFORMANCE_TEST) PERFORMANCE_ZOOM else area.zoom)
            .build()
    }
    MapLibreMap(
        style = style,
        initialCamera = initialCamera,
        modifier = modifier.fillMaxSize(),
        runBenchmark = runBenchmark,
    )
}

private const val PERFORMANCE_ZOOM = 14.0
