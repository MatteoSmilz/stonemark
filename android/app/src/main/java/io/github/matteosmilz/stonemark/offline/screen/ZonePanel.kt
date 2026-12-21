package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.offline.download.NetworkKind
import io.github.matteosmilz.stonemark.offline.zones.ZoneStatus
import io.github.matteosmilz.stonemark.ui.theme.BottomSheetShape
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget
import io.github.matteosmilz.stonemark.util.formatBytes

@Composable
fun ZonePanel(
    zone: Zone,
    label: String,
    status: ZoneStatus,
    free: Long,
    network: NetworkKind,
    inner: Int,
    onEnter: () -> Unit,
    onDownload: (waitForWifi: Boolean) -> Unit,
    onStartNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = zone.downloadSize + (zone.search?.size ?: 0)
    Surface(shape = BottomSheetShape, shadowElevation = 8.dp, modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            modifier = Modifier.navigationBarsPadding().padding(Spacing.l),
        ) {
            Column {
                Text(zone.name, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "$label · mappa, rilievo, curve e ricerca",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                Figure(formatBytes(size), "da scaricare")
                Figure(formatBytes(free), "liberi sul telefono")
            }
            if (inner > 0) {
                OutlinedButton(onClick = onEnter, modifier = Modifier.fillMaxWidth().height(TouchTarget.field)) {
                    Text(if (inner == 1) "Vedi il gruppo interno" else "Vedi i $inner gruppi interni")
                }
            }
            when (status) {
                ZoneStatus.WAITING_WIFI -> {
                    Notice("Partirà da sola con il Wi-Fi. Se ti va bene la rete mobile, puoi scaricarla subito.")
                    WideButton("Scarica ora", onStartNow)
                }

                ZoneStatus.AVAILABLE -> DownloadActions(size, free, network, onDownload)

                ZoneStatus.DOWNLOADING, ZoneStatus.QUEUED -> DisabledButton("In corso")

                ZoneStatus.NEEDS_UPDATE -> DisabledButton("Già scaricata, da aggiornare")

                ZoneStatus.DOWNLOADED -> DisabledButton("Già scaricata")
            }
        }
    }
}

@Composable
private fun Figure(value: String, caption: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
