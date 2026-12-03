package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.offline.Storage
import io.github.matteosmilz.stonemark.offline.ZoneItem
import io.github.matteosmilz.stonemark.offline.ZoneStatus
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.util.formatBytes
import io.github.matteosmilz.stonemark.util.formatDay
import uniffi.stonemark_ffi.ZoneKind

@Composable
fun StorageRow(zones: Int, storage: Storage, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${zones} ${if (zones == 1) "zona" else "zone"} · ${formatBytes(storage.used)}",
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
fun ZoneList(zones: List<ZoneItem>, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        Column {
            zones.forEachIndexed { index, zone ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 40.dp),
                    )
                }
                ZoneRow(zone)
            }
        }
    }
}

@Composable
private fun ZoneRow(zone: ZoneItem) {
    val color = statusColor(zone.status)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.m),
    ) {
        Box(Modifier.size(12.dp).background(color, MaterialTheme.shapes.extraSmall))
        Column(Modifier.weight(1f).padding(start = Spacing.m)) {
            Text(zone.name, style = MaterialTheme.typography.titleMedium)
            val details = when (zone.status) {
                ZoneStatus.DOWNLOADED -> "${kindName(zone.kind)} · ${formatBytes(zone.size)} · ${formatDay(zone.downloadedAt)}"
                ZoneStatus.NEEDS_UPDATE -> "${kindName(zone.kind)} · aggiornamento disponibile"
            }
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = if (zone.status == ZoneStatus.NEEDS_UPDATE) color else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (zone.status == ZoneStatus.NEEDS_UPDATE) FontWeight.SemiBold else null,
            )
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

private val IntrinsicMinHeight = 48.dp
