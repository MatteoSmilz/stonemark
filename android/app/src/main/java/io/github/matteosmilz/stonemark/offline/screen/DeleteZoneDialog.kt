package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import io.github.matteosmilz.stonemark.offline.download.ZoneDeletion
import io.github.matteosmilz.stonemark.offline.zones.ZoneItem
import io.github.matteosmilz.stonemark.util.formatBytes

@Composable
fun DeleteZoneDialog(zone: ZoneItem, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val freed by produceState<Long?>(null, zone.id) {
        value = runCatching { ZoneDeletion.size(context, zone.id) }.getOrNull()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminare ${zone.name}?") },
        text = {
            val space = freed?.let { "Libera ${formatBytes(it)}." } ?: "Calcolo lo spazio che si libera…"
            Text("$space Potrai scaricarla di nuovo quando vuoi.")
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Elimina", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
