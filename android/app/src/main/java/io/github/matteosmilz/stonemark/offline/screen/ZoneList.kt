package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.offline.zones.Storage
import io.github.matteosmilz.stonemark.offline.zones.ZoneItem
import io.github.matteosmilz.stonemark.offline.zones.ZoneStatus
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.util.formatBytes
import io.github.matteosmilz.stonemark.util.formatDay
import uniffi.stonemark_ffi.ZoneKind

@Composable
fun StorageRow(zones: Int, storage: Storage, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "$zones ${if (zones == 1) "zona" else "zone"} · ${formatBytes(storage.used)}",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${formatBytes(storage.free)} liberi sul telefono",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { storage.used.toFloat() / (storage.used + storage.free).coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
            drawStopIndicator = {},
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

@Composable
fun ZoneList(
    zones: List<ZoneItem>,
    onCancel: (String) -> Unit,
    onStartNow: (String) -> Unit,
    onDelete: (ZoneItem) -> Unit,
    onZoneClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        Column {
            zones.forEachIndexed { index, zone ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 40.dp),
                    )
                }
                ZoneRow(zone, onCancel, onStartNow, onDelete, onZoneClick)
            }
        }
    }
}

@Composable
private fun ZoneRow(
    zone: ZoneItem,
    onCancel: (String) -> Unit,
    onStartNow: (String) -> Unit,
    onDelete: (ZoneItem) -> Unit,
    onClick: (String) -> Unit,
) {
    val color = statusColor(zone.status)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(zone.id) }
            .padding(start = Spacing.m, end = Spacing.xs, top = Spacing.m, bottom = Spacing.m),
    ) {
        Box(Modifier.size(12.dp).background(color, MaterialTheme.shapes.extraSmall))
        Column(Modifier.weight(1f).padding(start = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(zone.name, style = MaterialTheme.typography.titleMedium)
            val details = when (zone.status) {
                ZoneStatus.DOWNLOADED -> "${kindName(
                    zone.kind,
                )} · ${formatBytes(zone.size)} · ${formatDay(zone.downloadedAt)}"

                ZoneStatus.NEEDS_UPDATE -> "${kindName(zone.kind)} · aggiornamento disponibile"

                ZoneStatus.DOWNLOADING -> {
                    val done = (zone.size * (zone.progress ?: 0f)).toLong()
                    "In corso · ${formatBytes(done)} di ${formatBytes(zone.size)}"
                }

                ZoneStatus.QUEUED -> "In attesa · ${formatBytes(zone.size)}"

                ZoneStatus.WAITING_WIFI -> "In attesa del Wi-Fi · ${formatBytes(zone.size)}"

                ZoneStatus.AVAILABLE -> formatBytes(zone.size)
            }
            val highlighted = zone.status != ZoneStatus.DOWNLOADED
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlighted) color else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (highlighted) FontWeight.SemiBold else null,
            )
            if (zone.status == ZoneStatus.DOWNLOADING) {
                LinearProgressIndicator(
                    progress = { zone.progress ?: 0f },
                    color = color,
                    modifier = Modifier.fillMaxWidth(),
                    drawStopIndicator = {},
                )
            }
        }
        when (zone.status) {
            ZoneStatus.WAITING_WIFI -> Row {
                TextButton(onClick = { onStartNow(zone.id) }, contentPadding = COMPACT_BUTTON) { Text("Scarica ora") }
                TextButton(onClick = { onCancel(zone.id) }, contentPadding = COMPACT_BUTTON) { Text("Annulla") }
            }

            ZoneStatus.DOWNLOADING, ZoneStatus.QUEUED -> TextButton(onClick = { onCancel(zone.id) }) { Text("Annulla") }

            ZoneStatus.DOWNLOADED, ZoneStatus.NEEDS_UPDATE -> ZoneMenu(zone, onDelete)

            else -> Unit
        }
    }
}

private fun kindName(kind: ZoneKind) = when (kind) {
    ZoneKind.REGION -> "Regione"
    ZoneKind.GROUP -> "Gruppo montuoso"
    ZoneKind.AREA -> "Area disegnata"
    ZoneKind.OVERVIEW -> "Panoramica"
}

@Composable
fun EmptyZones(modifier: Modifier = Modifier) {
    Text(
        "Nessuna zona scaricata. Le zone scaricate funzionano senza rete: mappa, rilievo, curve e ricerca.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.height(IntrinsicMinHeight).padding(vertical = Spacing.s),
    )
}

@Composable
fun AddZoneRow(icon: Int, title: String, description: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(
                    40.dp,
                ).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small),
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).padding(start = Spacing.m)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painterResource(R.drawable.ic_chevron_left),
                contentDescription = null,
                modifier = Modifier.rotate(180f),
            )
        }
    }
}

@Composable
private fun ZoneMenu(zone: ZoneItem, onDelete: (ZoneItem) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_ellipsis), contentDescription = "Opzioni per ${zone.name}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Elimina") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_trash), contentDescription = null) },
                onClick = {
                    open = false
                    onDelete(zone)
                },
            )
        }
    }
}

private val IntrinsicMinHeight = 48.dp

private val COMPACT_BUTTON = PaddingValues(horizontal = Spacing.s, vertical = 0.dp)
