package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import org.maplibre.android.camera.CameraPosition

@Composable
fun MapOverlay(
    camera: CameraPosition?,
    attribution: List<String>,
    modifier: Modifier = Modifier,
    buttons: @Composable ColumnScope.() -> Unit = {},
    top: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            modifier = Modifier.align(
                Alignment.TopCenter,
            ).statusBarsPadding().padding(horizontal = Spacing.m, vertical = Spacing.s),
            content = top,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(Spacing.m),
            content = buttons,
        )
        Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(Spacing.m)) {
            val target = camera?.target
            if (target != null) ScaleBar(target.latitude, camera.zoom)
            Attribution(attribution)
        }
    }
}
