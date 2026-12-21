package io.github.matteosmilz.stonemark

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.matteosmilz.stonemark.map.MapScreen
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.navigation.ActivitiesRoute
import io.github.matteosmilz.stonemark.navigation.ActivityRoute
import io.github.matteosmilz.stonemark.navigation.DrawAreaRoute
import io.github.matteosmilz.stonemark.navigation.GroupPickerRoute
import io.github.matteosmilz.stonemark.navigation.MapRoute
import io.github.matteosmilz.stonemark.navigation.OfflineMapsRoute
import io.github.matteosmilz.stonemark.navigation.RegionPickerRoute
import io.github.matteosmilz.stonemark.navigation.TrimRoute
import io.github.matteosmilz.stonemark.offline.download.AutoUpdates
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloads
import io.github.matteosmilz.stonemark.offline.screen.DrawAreaScreen
import io.github.matteosmilz.stonemark.offline.screen.OfflineMapsScreen
import io.github.matteosmilz.stonemark.offline.screen.PickerKind
import io.github.matteosmilz.stonemark.offline.screen.ZonePickerScreen
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.tracking.history.ActivitiesScreen
import io.github.matteosmilz.stonemark.tracking.history.ActivityScreen
import io.github.matteosmilz.stonemark.tracking.history.TrimScreen
import io.github.matteosmilz.stonemark.tracking.record.FinishDialog
import io.github.matteosmilz.stonemark.ui.components.TabBar
import io.github.matteosmilz.stonemark.ui.components.TabRoutes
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
    val top = backStack.lastOrNull()
    val showBar = top in TabRoutes
    val recording by Recording.state.collectAsState()
    val finishRequest by Recording.finishRequest.collectAsState()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) TabBar(selected = top, onSelect = { tab -> select(backStack, tab) })
        },
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier
                .padding(padding)
                .then(if (showBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier),
            entryProvider = entryProvider {
                entry<MapRoute> {
                    MapScreen(
                        source = source,
                        session = session,
                        camera = camera,
                        runBenchmark = runBenchmark,
                        onOpenOfflineMaps = { backStack.add(OfflineMapsRoute) },
                        onActivityFinished = { id -> openSummary(backStack, id) },
                    )
                }
                entry<ActivitiesRoute> {
                    ActivitiesScreen(
                        onOpen = { id -> backStack.add(ActivityRoute(id)) },
                        onOpenMap = { select(backStack, MapRoute) },
                    )
                }
                entry<ActivityRoute> { route ->
                    ActivityScreen(
                        route.id,
                        session,
                        onBack = { backStack.removeLastOrNull() },
                        onTrim = { backStack.add(TrimRoute(route.id)) },
                    )
                }
                entry<TrimRoute> { route ->
                    TrimScreen(route.id, session, onBack = { backStack.removeLastOrNull() })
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

    finishRequest?.let { request ->
        val active = recording as? RecordingState.Active
        if (active == null) {
            LaunchedEffect(request) { Recording.clearFinishRequest() }
        } else {
            FinishDialog(
                state = active,
                drivingSinceMs = request.drivingSinceMs ?: active.drivingSinceMs,
                onFinish = { cutMs ->
                    Recording.clearFinishRequest()
                    Recording.finish(context, cutMs)
                    openSummary(backStack, active.id)
                },
                onDiscard = {
                    Recording.clearFinishRequest()
                    Recording.discard(context)
                },
                onDismiss = { Recording.clearFinishRequest() },
            )
        }
    }
}

private fun select(backStack: MutableList<NavKey>, tab: NavKey) {
    while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    if (tab != MapRoute) backStack.add(tab)
}

private fun openSummary(backStack: MutableList<NavKey>, id: Long) {
    select(backStack, ActivitiesRoute)
    backStack.add(ActivityRoute(id))
}
