package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.map.layers.LayerSection
import io.github.matteosmilz.stonemark.map.layers.MapElement
import io.github.matteosmilz.stonemark.map.layers.MapLayers
import io.github.matteosmilz.stonemark.ui.theme.BottomSheetShape
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersSheet(
    layers: MapLayers,
    onChange: (MapLayers) -> Unit,
    onDismiss: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    updateAvailable: Boolean,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, shape = BottomSheetShape) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Spacing.m)) {
            Text(
                "Livelli",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
            for (section in LayerSection.entries) {
                Text(
                    section.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(
                        start = Spacing.l,
                        end = Spacing.l,
                        top = Spacing.m,
                        bottom = Spacing.xs,
                    ),
                )
                for (element in MapElement.entries.filter { it.section == section }) {
                    ElementRow(
                        element = element,
                        checked = layers.isVisible(element),
                        onChange = { onChange(layers.with(element, it)) },
                    )
                }
            }
            TextButton(
                onClick = { onChange(MapLayers()) },
                enabled = !layers.isComplete,
                modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            ) { Text("Ripristina") }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = Spacing.s),
            )
            val scope = rememberCoroutineScope()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            delay(PRESS_FEEDBACK_MS)
                            onOpenOfflineMaps()
                        }
                    }
                    .padding(horizontal = Spacing.l, vertical = Spacing.m),
            ) {
                Icon(painterResource(R.drawable.ic_download), contentDescription = null)
                Column(Modifier.weight(1f).padding(start = Spacing.m)) {
                    Text("Mappe offline", style = MaterialTheme.typography.titleMedium)
                    if (updateAvailable) {
                        Text(
                            "Aggiornamento disponibile",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Icon(
                    painterResource(R.drawable.ic_chevron_left),
                    contentDescription = null,
                    modifier = Modifier.rotate(180f),
                )
            }
        }
    }
}

@Composable
private fun ElementRow(element: MapElement, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.l, vertical = Spacing.s),
    ) {
        Column(Modifier.weight(1f)) {
            Text(element.title, style = MaterialTheme.typography.titleMedium)
            Text(
                element.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

private const val PRESS_FEEDBACK_MS = 150L
