package io.github.matteosmilz.stonemark.tracking.record

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.Stone300
import io.github.matteosmilz.stonemark.ui.theme.Stone900
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import io.github.matteosmilz.stonemark.ui.theme.White

@Composable
internal fun RecordingBadge(paused: Boolean, modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "registrazione").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse),
        label = "pallino",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = modifier
            .shadow(6.dp, CircleShape)
            .background(Stone900, CircleShape)
            .padding(horizontal = Spacing.m, vertical = Spacing.s),
    ) {
        Box(
            Modifier
                .size(10.dp)
                .alpha(if (paused) 1f else pulse)
                .background(if (paused) Stone300 else StonemarkTheme.colors.recording, CircleShape),
        )
        Text(
            if (paused) "In pausa" else "In registrazione",
            style = MaterialTheme.typography.titleMedium,
            color = White,
        )
    }
}

private const val PULSE_MS = 900
