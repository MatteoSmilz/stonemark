package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.online.OnlineState
import io.github.matteosmilz.stonemark.offline.download.DownloadProgress
import io.github.matteosmilz.stonemark.offline.download.NetworkKind
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloads
import io.github.matteosmilz.stonemark.offline.download.rememberNetworkKind
import io.github.matteosmilz.stonemark.offline.download.rememberNotificationAccess
import io.github.matteosmilz.stonemark.offline.zones.ZoneItem
import io.github.matteosmilz.stonemark.offline.zones.ZoneStatus
import io.github.matteosmilz.stonemark.offline.zones.labelPoint
import io.github.matteosmilz.stonemark.ui.theme.Amber100
import io.github.matteosmilz.stonemark.ui.theme.Amber900
import io.github.matteosmilz.stonemark.ui.theme.BottomSheetShape
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget
import io.github.matteosmilz.stonemark.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.ZoneKind

@Composable
fun RegionPickerScreen(session: MapSession?, onBack: () -> Unit, onDownloadStarted: () -> Unit) {
    val notifications = rememberNotificationAccess()
    val network = rememberNetworkKind()
    val state = session?.state?.collectAsState()?.value as? OnlineState.Ready ?: return
    val context = LocalContext.current
    val active by remember { ZoneDownloads.active(context) }.collectAsState(emptyMap())
    val completed by remember { ZoneDownloads.completed(context) }.collectAsState(0)
    val downloaded by produceState(emptyList<ZoneItem>(), state, completed) {
        value = withContext(Dispatchers.IO) { OfflineZones.load(context, state) }
    }
    val free by produceState(0L, completed) {
        value = withContext(Dispatchers.IO) { OfflineZones.storage(context).free }
    }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }

    val regions = remember(state) { state.catalog.zones.filter { it.kind == "region" } }
    val items = remember(regions, downloaded, active) {
        regions.map { zone -> regionItem(zone, downloaded, active) }
    }

    Box(Modifier.fillMaxSize()) {
        ZonesMap(
            style = state.style,
            zones = items,
            home = state.catalog.italyBounds(),
            selected = selected,
            onZoneClick = { selected = it },
            modifier = Modifier.fillMaxSize(),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            modifier = Modifier.statusBarsPadding().padding(Spacing.m),
        ) {
            Surface(onClick = onBack, shape = MaterialTheme.shapes.medium, shadowElevation = 6.dp_) {
                Box(Modifier.size(TouchTarget.field), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Indietro")
                }
            }
            Surface(shape = MaterialTheme.shapes.extraLarge, shadowElevation = 6.dp_, modifier = Modifier.weight(1f)) {
                Text(
                    "Tocca una regione",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                )
            }
        }
        val zone = regions.find { it.id == selected }
        val item = items.find { it.id == selected }
        if (zone != null && item != null) {
            RegionPanel(
                zone = zone,
                status = item.status,
                free = free,
                network = network,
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

private fun regionItem(zone: Zone, downloaded: List<ZoneItem>, active: Map<String, DownloadProgress>): ZoneItem {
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
        kind = ZoneKind.REGION,
        size = zone.downloadSize + (zone.search?.size ?: 0),
        downloadedAt = existing?.downloadedAt ?: 0,
        status = status,
        boundary = zone.boundary.toString(),
        label = zone.labelPoint,
    )
}

@Composable
private fun RegionPanel(
    zone: Zone,
    status: ZoneStatus,
    free: Long,
    network: NetworkKind,
    onDownload: (waitForWifi: Boolean) -> Unit,
    onStartNow: () -> Unit,
    modifier: Modifier,
) {
    val size = zone.downloadSize + (zone.search?.size ?: 0)
    val required = OfflineZones.requiredSpace(size)
    Surface(shape = BottomSheetShape, shadowElevation = 8.dp, modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            modifier = Modifier.navigationBarsPadding().padding(Spacing.l),
        ) {
            Column {
                Text(zone.name, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Regione · mappa, rilievo, curve e ricerca",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                Figure(formatBytes(size), "da scaricare")
                Figure(formatBytes(free), "liberi sul telefono")
            }
            when {
                status == ZoneStatus.WAITING_WIFI -> {
                    Notice("Partirà da sola con il Wi-Fi. Se ti va bene la rete mobile, puoi scaricarla subito.")
                    Button(
                        onClick = { onStartNow() },
                        modifier = Modifier.fillMaxWidth().height(TouchTarget.field),
                    ) { Text("Scarica ora") }
                }
                status != ZoneStatus.AVAILABLE -> DisabledButton(
                    when (status) {
                        ZoneStatus.DOWNLOADING, ZoneStatus.QUEUED -> "In corso"
                        ZoneStatus.NEEDS_UPDATE -> "Già scaricata, da aggiornare"
                        else -> "Già scaricata"
                    },
                )
                free < required -> {
                    Notice("Servono ${formatBytes(required)} liberi, sul telefono ne restano ${formatBytes(free)}.")
                    DisabledButton("Spazio insufficiente")
                }
                network == NetworkKind.METERED -> {
                    Notice("Sei sulla rete mobile. Puoi scaricare ora o aspettare il Wi-Fi: il download partirà da solo.")
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        OutlinedButton(onClick = { onDownload(true) }, modifier = Modifier.weight(1f).height(TouchTarget.field)) {
                            Text("Aspetta il Wi-Fi")
                        }
                        Button(onClick = { onDownload(false) }, modifier = Modifier.weight(1f).height(TouchTarget.field)) {
                            Text("Scarica ora")
                        }
                    }
                }
                network == NetworkKind.NONE -> Button(
                    onClick = { onDownload(false) },
                    modifier = Modifier.fillMaxWidth().height(TouchTarget.field),
                ) { Text("Scarica quando c'è rete") }
                else -> Button(
                    onClick = { onDownload(false) },
                    modifier = Modifier.fillMaxWidth().height(TouchTarget.field),
                ) { Text("Scarica") }
            }
        }
    }
}

@Composable
private fun DisabledButton(text: String) {
    Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(TouchTarget.field)) { Text(text) }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Amber900,
        modifier = Modifier
            .fillMaxWidth()
            .background(Amber100, MaterialTheme.shapes.small)
            .padding(Spacing.m),
    )
}

@Composable
private fun Figure(value: String, caption: String) {
    Column {
        Text(value, style = io.github.matteosmilz.stonemark.ui.theme.StatTextStyles.medium)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val Int.dp_ get() = androidx.compose.ui.unit.Dp(this.toFloat())
