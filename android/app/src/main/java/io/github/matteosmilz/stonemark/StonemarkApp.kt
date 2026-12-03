package io.github.matteosmilz.stonemark

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.matteosmilz.stonemark.map.MapScreen
import io.github.matteosmilz.stonemark.map.MapSource
import io.github.matteosmilz.stonemark.navigation.MapRoute
import io.github.matteosmilz.stonemark.navigation.OfflineMapsRoute
import io.github.matteosmilz.stonemark.offline.screen.OfflineMapsScreen
import org.maplibre.android.camera.CameraPosition

@Composable
fun StonemarkApp(source: MapSource, camera: CameraPosition?, runBenchmark: Boolean) {
    val backStack = rememberNavBackStack(MapRoute)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<MapRoute> {
                MapScreen(
                    source = source,
                    camera = camera,
                    runBenchmark = runBenchmark,
                    onOpenOfflineMaps = { backStack.add(OfflineMapsRoute) },
                )
            }
            entry<OfflineMapsRoute> {
                OfflineMapsScreen(onBack = { backStack.removeLastOrNull() })
            }
        },
    )
}
