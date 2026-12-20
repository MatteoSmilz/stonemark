package io.github.matteosmilz.stonemark.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import io.github.matteosmilz.stonemark.navigation.ActivitiesRoute
import io.github.matteosmilz.stonemark.navigation.MapRoute
import io.github.matteosmilz.stonemark.ui.icons.StonemarkIcons

val TabRoutes: List<NavKey> = listOf(MapRoute, ActivitiesRoute)

@Composable
fun TabBar(selected: NavKey?, onSelect: (NavKey) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            Tab(MapRoute, "Mappa", StonemarkIcons.TabMap, selected, onSelect)
            Tab(ActivitiesRoute, "Attività", StonemarkIcons.TabActivities, selected, onSelect)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Tab(
    route: NavKey,
    label: String,
    icon: Painter,
    selected: NavKey?,
    onSelect: (NavKey) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    NavigationBarItem(
        selected = route == selected,
        onClick = { onSelect(route) },
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.onPrimaryContainer,
            selectedTextColor = colors.primary,
            indicatorColor = colors.primaryContainer,
            unselectedIconColor = colors.onSurfaceVariant,
            unselectedTextColor = colors.onSurfaceVariant,
        ),
    )
}
