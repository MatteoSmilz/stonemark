package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.matteosmilz.stonemark.ui.components.SEARCH_PLACEHOLDER
import io.github.matteosmilz.stonemark.ui.components.SearchShell

@Composable
fun SearchBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    SearchShell(modifier, onClick = onClick) {
        Text(
            SEARCH_PLACEHOLDER,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
