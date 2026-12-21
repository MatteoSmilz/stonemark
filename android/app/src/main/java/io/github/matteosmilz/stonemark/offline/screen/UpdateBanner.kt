package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.offline.zones.PendingUpdate
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.util.formatBytes
import io.github.matteosmilz.stonemark.util.formatVersionDate

@Composable
fun UpdateBanner(
    update: PendingUpdate,
    free: Long,
    updating: Boolean,
    onUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val required = OfflineZones.requiredSpace(update.size)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(Spacing.m)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dpSmall)) {
                Text("Aggiornamento disponibile", style = MaterialTheme.typography.titleMedium)
                val zones = update.visibleCount
                val details = when {
                    updating -> "Aggiornamento in corso: si passa alla mappa nuova quando ci sono tutte le zone"

                    free < required -> "Servono ${formatBytes(required)} liberi, ne restano ${formatBytes(free)}"

                    else -> "Mappa del ${formatVersionDate(
                        update.version,
                    )} · $zones ${if (zones == 1) "zona" else "zone"}, ${formatBytes(update.size)}"
                }
                Text(
                    details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (!updating && free >= required) {
                Button(onClick = onUpdate, modifier = Modifier.padding(start = Spacing.s)) { Text("Aggiorna") }
            }
        }
    }
}

private val Int.dpSmall get() = androidx.compose.ui.unit.Dp(toFloat())
