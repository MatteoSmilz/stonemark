package io.github.matteosmilz.stonemark.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget

const val SEARCH_PLACEHOLDER = "Cerca cime, rifugi, località"

@Composable
fun SearchShell(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    below: @Composable ColumnScope.() -> Unit = {},
    content: @Composable RowScope.() -> Unit,
) {
    val sized = modifier.fillMaxWidth()
    val shape = MaterialTheme.shapes.extraLarge
    val color = MaterialTheme.colorScheme.surface
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, shadowElevation = ELEVATION, modifier = sized) {
            ShellColumn(content, below)
        }
    } else {
        Surface(shape = shape, color = color, shadowElevation = ELEVATION, modifier = sized) {
            ShellColumn(content, below)
        }
    }
}

@Composable
private fun ShellColumn(content: @Composable RowScope.() -> Unit, below: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.animateContentSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(TouchTarget.field).padding(horizontal = Spacing.m),
        ) {
            Icon(
                painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(Spacing.m))
            content()
        }
        below()
    }
}

private val ELEVATION = 6.dp
