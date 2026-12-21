package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.online.OnlineState
import io.github.matteosmilz.stonemark.offline.download.AutoUpdates
import io.github.matteosmilz.stonemark.offline.download.NetworkKind
import io.github.matteosmilz.stonemark.offline.download.Overview
import io.github.matteosmilz.stonemark.offline.download.ZoneDeletion
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloads
import io.github.matteosmilz.stonemark.offline.download.rememberNetworkKind
import io.github.matteosmilz.stonemark.offline.download.rememberNotificationAccess
import io.github.matteosmilz.stonemark.offline.zones.DrawnArea
import io.github.matteosmilz.stonemark.offline.zones.DrawnAreas
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.offline.zones.PendingUpdate
import io.github.matteosmilz.stonemark.offline.zones.Storage
import io.github.matteosmilz.stonemark.offline.zones.ZoneItem
import io.github.matteosmilz.stonemark.offline.zones.ZoneLookup
import io.github.matteosmilz.stonemark.offline.zones.withDownloads
import io.github.matteosmilz.stonemark.ui.components.TopBar
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLngBounds
import uniffi.stonemark_ffi.OfflineException

@Composable
fun OfflineMapsScreen(
    session: MapSession?,
    onBack: () -> Unit,
    onAddRegion: () -> Unit,
    onAddArea: () -> Unit,
    onAddGroup: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopBar("Mappe offline", onBack = onBack)
        val state = session?.state?.collectAsState()?.value
        if (state is OnlineState.Ready) {
            Content(state, onAddRegion, onAddArea, onAddGroup)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Catalogo non disponibile", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private data class OfflineData(
    val zones: List<ZoneItem>,
    val storage: Storage,
    val update: PendingUpdate?,
    val known: List<Zone>,
)

@Composable
private fun Content(state: OnlineState.Ready, onAddRegion: () -> Unit, onAddArea: () -> Unit, onAddGroup: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val notifications = rememberNotificationAccess()
    val network = rememberNetworkKind()
    var autoUpdates by remember { mutableStateOf(AutoUpdates.isEnabled(context)) }

    val active by remember { ZoneDownloads.active(context) }.collectAsState(emptyMap())
    val completed by remember { ZoneDownloads.completed(context) }.collectAsState(0)
    var deletions by remember { mutableIntStateOf(0) }
    val data by produceState<OfflineData?>(null, state, completed, deletions) {
        value = withContext(Dispatchers.IO) {
            OfflineData(
                zones = OfflineZones.load(context, state),
                storage = OfflineZones.storage(context),
                update = OfflineZones.pendingUpdate(context, state),
                known = ZoneLookup.all(context, state.catalog),
            )
        }
    }

    val downloaded = data?.zones.orEmpty()
    val known = data?.known ?: state.catalog.zones
    val zones = remember(downloaded, active, known) { withDownloads(downloaded, active.values, known) }
    val home = remember(data) { data?.let { boundsOf(it.zones) ?: state.catalog.italyBounds() } }
    var focus by remember { mutableStateOf<ZoneFocus?>(null) }
    var deleting by remember { mutableStateOf<ZoneItem?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            ZonesMap(
                style = state.style,
                zones = zones,
                home = home,
                focus = focus,
                zoomToZone = true,
                modifier = Modifier
                    .padding(horizontal = Spacing.m)
                    .fillMaxWidth()
                    .height(MAP_HEIGHT)
                    .clip(MaterialTheme.shapes.large),
            )
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.m),
            ) {
                data?.update?.let { update ->
                    UpdateBanner(
                        update = update,
                        free = data?.storage?.free ?: 0,
                        updating = update.zones.any { it.id in active },
                        onUpdate = {
                            notifications.request {
                                ZoneDownloads.enqueueUpdate(
                                    context,
                                    state.latest,
                                    update.zones,
                                    waitForWifi = network == NetworkKind.METERED,
                                )
                            }
                        },
                        modifier = Modifier.padding(top = Spacing.m),
                    )
                }
                data?.let {
                    StorageRow(
                        downloaded.size,
                        it.storage,
                        Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.m),
                    )
                }
                SectionTitle("Scaricate", Modifier.padding(start = Spacing.xs, top = Spacing.s, bottom = Spacing.s))
                if (data != null && zones.isEmpty()) {
                    EmptyZones(Modifier.padding(horizontal = Spacing.xs))
                } else {
                    ZoneList(
                        zones,
                        onCancel = { id ->
                            ZoneDownloads.cancel(context, id)
                            if (id.startsWith(DrawnArea.ID_PREFIX) && downloaded.none { it.id == id }) {
                                DrawnAreas.remove(context, id)
                            }
                        },
                        onStartNow = { id ->
                            ZoneLookup.find(context, state.catalog, id)?.let { resolved ->
                                ZoneDownloads.enqueue(
                                    context,
                                    state.catalog,
                                    resolved.zone,
                                    waitForWifi = false,
                                    replace = true,
                                )
                            }
                        },
                        onDelete = { deleting = it },
                        onZoneClick = { id -> focus = ZoneFocus(id, (focus?.request ?: 0) + 1) },
                    )
                }
                SectionTitle(
                    "Aggiungi una zona",
                    Modifier.padding(start = Spacing.xs, top = Spacing.l, bottom = Spacing.s),
                )
                AddZoneRow(R.drawable.ic_map, "Una regione", "Tocca la regione sulla mappa", onAddRegion)
                Box(Modifier.height(Spacing.s))
                AddZoneRow(
                    R.drawable.ic_mountain,
                    "Un gruppo montuoso",
                    "Le Grigne, il Brenta, il Gran Sasso…",
                    onAddGroup,
                )
                Box(Modifier.height(Spacing.s))
                AddZoneRow(R.drawable.ic_square, "Un'area", "Inquadra sulla mappa la zona che ti serve", onAddArea)
                SectionTitle("Aggiornamenti", Modifier.padding(start = Spacing.xs, top = Spacing.l, bottom = Spacing.s))
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = autoUpdates, role = Role.Switch) { enabled ->
                                autoUpdates = enabled
                                AutoUpdates.setEnabled(context, enabled)
                            }
                            .padding(Spacing.m),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Aggiorna automaticamente con il Wi-Fi", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Una volta al giorno controlla se c'è una mappa più recente per le tue zone",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = autoUpdates, onCheckedChange = null)
                    }
                }
                Box(Modifier.height(Spacing.l))
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    deleting?.let { zone ->
        DeleteZoneDialog(
            zone = zone,
            onConfirm = {
                deleting = null
                scope.launch {
                    val message = try {
                        val freed = ZoneDeletion.delete(context, zone.id)
                        "${zone.name} eliminata · liberati ${formatBytes(freed)}"
                    } catch (error: OfflineException) {
                        "Non riesco a eliminare ${zone.name}: ${error.message}"
                    }
                    deletions++
                    snackbar.showSnackbar(message)
                }
            },
            onDismiss = { deleting = null },
        )
    }
}

internal fun Catalog.italyBounds(): LatLngBounds? {
    val (west, south, east, north) = zones.find { it.kind == Overview.KIND }?.bounds ?: return null
    return LatLngBounds.from(north, east, south, west)
}

private fun boundsOf(zones: List<ZoneItem>): LatLngBounds? {
    val boxes = zones.mapNotNull(ZoneOverlay::bounds)
    if (boxes.isEmpty()) return null
    return LatLngBounds.Builder()
        .includes(boxes.flatMap { listOf(it.northEast, it.southWest) })
        .build()
}

private val MAP_HEIGHT = 300.dp
