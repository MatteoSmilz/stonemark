package io.github.matteosmilz.stonemark

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.matteosmilz.stonemark.map.MapScreen
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.navigation.DrawAreaRoute
import io.github.matteosmilz.stonemark.navigation.GroupPickerRoute
import io.github.matteosmilz.stonemark.navigation.MapRoute
import io.github.matteosmilz.stonemark.navigation.OfflineMapsRoute
import io.github.matteosmilz.stonemark.navigation.RegionPickerRoute
import io.github.matteosmilz.stonemark.offline.download.AutoUpdates
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloads
import io.github.matteosmilz.stonemark.offline.screen.DrawAreaScreen
import io.github.matteosmilz.stonemark.offline.screen.OfflineMapsScreen
import io.github.matteosmilz.stonemark.offline.screen.PickerKind
import io.github.matteosmilz.stonemark.offline.screen.ZonePickerScreen
import io.github.matteosmilz.stonemark.util.findActivity
import org.maplibre.android.camera.CameraPosition

@Composable
fun StonemarkApp(source: MapSource, camera: CameraPosition?, runBenchmark: Boolean) {
    val context = LocalContext.current
    val session = remember(source) {
        (source as? MapSource.Online)?.let { MapSession(context.applicationContext, it) }
    }
    LaunchedEffect(session) {
        session?.load(onZonesUpdated = { context.findActivity()?.recreate() })
    }
    val completed by remember { ZoneDownloads.completed(context) }.collectAsState(0)
    LaunchedEffect(session, completed) {
        session?.refreshIfUpdated()
    }
    LaunchedEffect(Unit) {
        AutoUpdates.scheduleIfEnabled(context)
    }

    val backStack = rememberNavBackStack(MapRoute)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<MapRoute> {
                MapScreen(
                    source = source,
                    session = session,
                    camera = camera,
                    runBenchmark = runBenchmark,
                    onOpenOfflineMaps = { backStack.add(OfflineMapsRoute) },
                )
            }
            entry<OfflineMapsRoute> {
                OfflineMapsScreen(
                    session = session,
                    onBack = { backStack.removeLastOrNull() },
                    onAddRegion = { backStack.add(RegionPickerRoute) },
                    onAddArea = { backStack.add(DrawAreaRoute) },
                    onAddGroup = { backStack.add(GroupPickerRoute) },
                )
            }
            entry<DrawAreaRoute> {
                DrawAreaScreen(
                    session = session,
                    onBack = { backStack.removeLastOrNull() },
                    onDownloadStarted = { backStack.removeLastOrNull() },
                )
            }
            entry<RegionPickerRoute> {
                ZonePickerScreen(
                    session = session,
                    kind = PickerKind.REGIONS,
                    onBack = { backStack.removeLastOrNull() },
                    onDownloadStarted = { backStack.removeLastOrNull() },
                )
            }
            entry<GroupPickerRoute> {
                ZonePickerScreen(
                    session = session,
                    kind = PickerKind.GROUPS,
                    onBack = { backStack.removeLastOrNull() },
                    onDownloadStarted = { backStack.removeLastOrNull() },
                )
            }
        },
    )
}
