package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import io.github.matteosmilz.stonemark.map.layers.LayerSection
import io.github.matteosmilz.stonemark.map.layers.MapElement
import io.github.matteosmilz.stonemark.map.layers.MapLayers
import io.github.matteosmilz.stonemark.ui.theme.BottomSheetShape
import io.github.matteosmilz.stonemark.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersSheet(layers: MapLayers, onChange: (MapLayers) -> Unit, onDismiss: () -> Unit) {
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
                    modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.xs),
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
