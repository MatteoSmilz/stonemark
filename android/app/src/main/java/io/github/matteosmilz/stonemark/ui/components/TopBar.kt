package io.github.matteosmilz.stonemark.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.ui.theme.Spacing

@Composable
fun TopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Spacing.xs, vertical = Spacing.s),
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Indietro")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}
