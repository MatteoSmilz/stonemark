package io.github.matteosmilz.stonemark.offline.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.online.OnlineState
import io.github.matteosmilz.stonemark.offline.download.DownloadProgress
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloads
import io.github.matteosmilz.stonemark.offline.download.rememberNetworkKind
import io.github.matteosmilz.stonemark.offline.download.rememberNotificationAccess
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.offline.zones.ZoneItem
import io.github.matteosmilz.stonemark.offline.zones.ZoneStatus
import io.github.matteosmilz.stonemark.offline.zones.labelPoint
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLngBounds
import uniffi.stonemark_ffi.ZoneKind

enum class PickerKind(val catalogKind: String, val prompt: String, val zoneKind: ZoneKind, val label: String) {
    REGIONS("region", "Tocca una regione", ZoneKind.REGION, "Regione"),
    GROUPS("group", "Tocca un gruppo montuoso", ZoneKind.GROUP, "Gruppo montuoso"),
}

@Composable
fun ZonePickerScreen(session: MapSession?, kind: PickerKind, onBack: () -> Unit, onDownloadStarted: () -> Unit) {
    val state = session?.state?.collectAsState()?.value as? OnlineState.Ready ?: return
    val context = LocalContext.current
    val network = rememberNetworkKind()
    val notifications = rememberNotificationAccess()
    val active by remember { ZoneDownloads.active(context) }.collectAsState(emptyMap())
    val completed by remember { ZoneDownloads.completed(context) }.collectAsState(0)
    val downloaded by produceState(emptyList<ZoneItem>(), state, completed) {
        value = withContext(Dispatchers.IO) { OfflineZones.load(context, state) }
    }
    val free by produceState(0L, completed) {
        value = withContext(Dispatchers.IO) { OfflineZones.storage(context).free }
    }

    val all = remember(state) { state.catalog.zones.filter { it.kind == kind.catalogKind } }
    val byId = remember(all) { all.associateBy { it.id } }
    val children = remember(all) { all.groupBy { it.parent } }
    var level by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var focus by remember { mutableStateOf<ZoneFocus?>(null) }

    val shown = children[level].orEmpty()
    val items = remember(shown, downloaded, active) { shown.map { zoneItem(it, kind.zoneKind, downloaded, active) } }

    fun frame(id: String, bounds: LatLngBounds?) {
        focus = ZoneFocus(id, (focus?.request ?: 0) + 1, bounds)
    }

    fun enter(zone: Zone) {
        level = zone.id
        selected = null
        frame(zone.id, zone.latLngBounds())
    }

    fun goUp() {
        val current = level?.let(byId::get) ?: return
        level = current.parent
        selected = current.id
        frame(current.id, current.parent?.let(byId::get)?.latLngBounds() ?: state.catalog.italyBounds())
    }

    BackHandler(enabled = level != null) { goUp() }

    Box(Modifier.fillMaxSize()) {
        ZonesMap(
            style = state.style,
            zones = items,
            home = state.catalog.italyBounds(),
            selected = selected,
            focus = focus,
            onZoneClick = { selected = it },
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            modifier = Modifier.statusBarsPadding().padding(Spacing.m),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                Surface(
                    onClick = { if (level != null) goUp() else onBack() },
                    shape = MaterialTheme.shapes.medium,
                    shadowElevation = 6.dp,
                ) {
                    Box(Modifier.size(TouchTarget.field), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Indietro")
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    shadowElevation = 6.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        level?.let(byId::get)?.name ?: kind.prompt,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                    )
                }
            }
            if (kind == PickerKind.GROUPS) {
                ZoneSearchField(all) { zone ->
                    level = zone.parent
                    selected = zone.id
                    frame(zone.id, zone.latLngBounds())
                }
            }
        }

        val zone = selected?.let(byId::get)
        val item = items.find { it.id == selected }
        if (zone != null && item != null) {
            ZonePanel(
                zone = zone,
                label = kind.label,
                status = item.status,
                free = free,
                network = network,
                inner = children[zone.id].orEmpty().size,
                onEnter = { enter(zone) },
                onDownload = { waitForWifi ->
                    notifications.request {
                        ZoneDownloads.enqueue(context, state.catalog, zone, waitForWifi)
                        onDownloadStarted()
                    }
                },
                onStartNow = {
                    ZoneDownloads.enqueue(context, state.catalog, zone, waitForWifi = false, replace = true)
                    onDownloadStarted()
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

private fun zoneItem(
    zone: Zone,
    kind: ZoneKind,
    downloaded: List<ZoneItem>,
    active: Map<String, DownloadProgress>,
): ZoneItem {
    val existing = downloaded.find { it.id == zone.id }
    val download = active[zone.id]
    val status = when {
        download?.running == true -> ZoneStatus.DOWNLOADING
        download?.waitingForWifi == true -> ZoneStatus.WAITING_WIFI
        download != null -> ZoneStatus.QUEUED
        existing != null -> existing.status
        else -> ZoneStatus.AVAILABLE
    }
    return ZoneItem(
        id = zone.id,
        name = zone.name,
        kind = kind,
        size = zone.downloadSize + (zone.search?.size ?: 0),
        downloadedAt = existing?.downloadedAt ?: 0,
        status = status,
        boundary = zone.boundary.toString(),
        label = zone.labelPoint,
    )
}

private fun Zone.latLngBounds(): LatLngBounds {
    val (west, south, east, north) = bounds
    return LatLngBounds.from(north, east, south, west)
}
