package io.github.matteosmilz.stonemark.tracking.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.map.screen.MapButton
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme

@Composable
fun RecordButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    MapButton(onClick, "Registra un'escursione", modifier) {
        Box(Modifier.size(18.dp).background(StonemarkTheme.colors.recording, CircleShape))
    }
}
