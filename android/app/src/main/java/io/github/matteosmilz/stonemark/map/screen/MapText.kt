package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle

object MapText {
    @Composable
    fun label(style: TextStyle): TextStyle = style.copy(
        color = MaterialTheme.colorScheme.onSurface,
        shadow = Shadow(color = MaterialTheme.colorScheme.surface, offset = Offset.Zero, blurRadius = HALO_BLUR),
    )

    private const val HALO_BLUR = 6f
}
