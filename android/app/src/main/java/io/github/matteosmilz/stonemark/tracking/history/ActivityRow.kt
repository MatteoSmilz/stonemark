package io.github.matteosmilz.stonemark.tracking.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.tracking.ui.hoursMinutes
import io.github.matteosmilz.stonemark.tracking.ui.kilometers
import io.github.matteosmilz.stonemark.tracking.ui.meters
import io.github.matteosmilz.stonemark.ui.icons.StonemarkIcons
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import uniffi.stonemark_ffi.ActivityEntry

@Composable
internal fun ActivityRow(entry: ActivityEntry, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
    ) {
        Box(
            contentAlignment = androidx.compose.ui.Alignment.Center,
            modifier = Modifier.size(40.dp).background(colors.surfaceVariant, MaterialTheme.shapes.small),
        ) {
            Icon(StonemarkIcons.TabActivities, contentDescription = null, tint = colors.primary)
        }
        Column(Modifier.weight(1f).padding(horizontal = Spacing.m)) {
            Text(
                activityTitle(entry.info),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                activityMoment(entry.info.startedMs),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
            Text("${kilometers(entry.distanceM)} km", style = MaterialTheme.typography.titleMedium)
            Text(
                "↑ ${meters(entry.gainM)} m · ${hoursMinutes(entry.totalMs)} h",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
