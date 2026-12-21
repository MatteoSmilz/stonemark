package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.offline.download.NetworkKind
import io.github.matteosmilz.stonemark.offline.zones.AreaEstimates
import io.github.matteosmilz.stonemark.ui.theme.BottomSheetShape
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.util.formatBytes
import java.util.Locale

@Composable
fun AreaPanel(
    name: String,
    onNameChange: (String) -> Unit,
    areaKm2: Double?,
    weight: WeightState,
    free: Long,
    network: NetworkKind,
    onDownload: (waitForWifi: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(shape = BottomSheetShape, shadowElevation = 8.dp, modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            modifier = Modifier.navigationBarsPadding().padding(Spacing.l),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text("Nome dell'area") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                Figure(areaKm2?.let { String.format(Locale.ITALIAN, "%,.0f km²", it) } ?: "–", "superficie")
                val size = when (weight) {
                    is WeightState.Ready -> formatBytes(weight.weight.download)
                    WeightState.Computing -> "Calcolo…"
                    else -> "–"
                }
                Figure(size, "da scaricare")
                Figure(formatBytes(free), "liberi")
            }
            when (weight) {
                WeightState.TooLarge -> {
                    Notice(
                        "Area troppo grande: al massimo ${String.format(
                            Locale.ITALIAN,
                            "%,.0f",
                            AreaEstimates.MAX_AREA_KM2,
                        )} km². " +
                            "Per zone più ampie scarica una regione.",
                    )
                    DisabledButton("Area troppo grande")
                }

                is WeightState.Failed -> {
                    Notice(weight.reason)
                    DisabledButton("Scarica")
                }

                is WeightState.Ready -> {
                    val shared = weight.weight.total - weight.weight.download
                    if (shared > 0) {
                        Text(
                            "${formatBytes(shared)} sono già sul telefono, con le zone che hai scaricato",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DownloadActions(weight.weight.download, free, network, onDownload)
                }

                else -> DisabledButton("Scarica")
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
