package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.matteosmilz.stonemark.offline.download.NetworkKind
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.ui.theme.Amber100
import io.github.matteosmilz.stonemark.ui.theme.Amber900
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget
import io.github.matteosmilz.stonemark.util.formatBytes

@Composable
fun DownloadActions(size: Long, free: Long, network: NetworkKind, onDownload: (waitForWifi: Boolean) -> Unit) {
    val required = OfflineZones.requiredSpace(size)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        when {
            free < required -> {
                Notice("Servono ${formatBytes(required)} liberi, sul telefono ne restano ${formatBytes(free)}.")
                DisabledButton("Spazio insufficiente")
            }

            network == NetworkKind.METERED -> {
                Notice("Sei sulla rete mobile. Puoi scaricare ora o aspettare il Wi-Fi: il download partirà da solo.")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    OutlinedButton(onClick = {
                        onDownload(true)
                    }, modifier = Modifier.weight(1f).height(TouchTarget.field)) {
                        Text("Aspetta il Wi-Fi")
                    }
                    Button(onClick = { onDownload(false) }, modifier = Modifier.weight(1f).height(TouchTarget.field)) {
                        Text("Scarica ora")
                    }
                }
            }

            network == NetworkKind.NONE -> WideButton("Scarica quando c'è rete") { onDownload(false) }

            else -> WideButton("Scarica") { onDownload(false) }
        }
    }
}

@Composable
fun WideButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(TouchTarget.field)) { Text(text) }
}

@Composable
fun DisabledButton(text: String) {
    Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(TouchTarget.field)) { Text(text) }
}

@Composable
fun Notice(text: String) {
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
