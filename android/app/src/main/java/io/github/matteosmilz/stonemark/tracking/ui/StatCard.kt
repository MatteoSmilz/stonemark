package io.github.matteosmilz.stonemark.tracking.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.theme.ColorPair
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.StatTextStyles
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import uniffi.stonemark_ffi.ElevationSource

@Composable
internal fun StatCard(
    value: String,
    unit: String,
    label: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    chip: @Composable (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = modifier
            .background(colors.surfaceVariant, MaterialTheme.shapes.medium)
            .padding(horizontal = Spacing.m, vertical = if (compact) Spacing.s else Spacing.m),
    ) {
        Row {
            Text(
                value,
                style = if (compact) StatTextStyles.medium else StatTextStyles.large,
                color = colors.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
            if (unit.isNotEmpty() && value != NONE) {
                Text(
                    " $unit",
                    style = StatTextStyles.unit,
                    color = colors.onSurface,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            chip?.invoke()
        }
    }
}

@Composable
internal fun SourceChip(source: ElevationSource) {
    val colors = MaterialTheme.colorScheme
    val (text, pair) = when (source) {
        ElevationSource.BAROMETER -> "barometro" to ColorPair(colors.primaryContainer, colors.onPrimaryContainer)
        ElevationSource.TERRAIN -> "terreno" to ColorPair(colors.primaryContainer, colors.onPrimaryContainer)
        ElevationSource.GPS -> "GPS" to StonemarkTheme.colors.difficultyE
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = pair.content,
        modifier = Modifier
            .background(pair.container, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = Spacing.s, vertical = 2.dp),
    )
}
