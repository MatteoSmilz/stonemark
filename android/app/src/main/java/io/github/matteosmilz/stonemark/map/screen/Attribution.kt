package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import io.github.matteosmilz.stonemark.ui.theme.Spacing

@Composable
fun Attribution(sources: List<String>, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Text(
        SHORT,
        style = MapText.label(MaterialTheme.typography.labelSmall),
        modifier = modifier.clickable { open = true }.padding(vertical = Spacing.xs),
    )
    if (open) {
        val links = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Fonti dei dati") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    sources.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text("Mappa disegnata con MapLibre", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Chiudi") } },
            dismissButton = {
                TextButton(onClick = { links.openUri(OSM_COPYRIGHT) }) { Text("Licenza di OpenStreetMap") }
            },
        )
    }
}

private const val SHORT = "© OpenStreetMap · TINITALY/INGV"
private const val OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright"
