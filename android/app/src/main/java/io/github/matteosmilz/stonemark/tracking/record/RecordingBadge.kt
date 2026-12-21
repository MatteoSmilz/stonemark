package io.github.matteosmilz.stonemark.tracking.record

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.tracking.GpsStatus
import io.github.matteosmilz.stonemark.tracking.ui.minutesOrHours
import io.github.matteosmilz.stonemark.tracking.ui.rememberElapsedMs
import io.github.matteosmilz.stonemark.tracking.ui.rememberElapsedRealtimeMs
import io.github.matteosmilz.stonemark.ui.theme.Amber200
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.Stone300
import io.github.matteosmilz.stonemark.ui.theme.Stone900
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import io.github.matteosmilz.stonemark.ui.theme.White
import kotlin.math.roundToInt

private data class Look(val dot: Color, val text: String, val pulsing: Boolean)

@Composable
internal fun RecordingBadge(paused: Boolean, stoppedSinceMs: Long?, gps: GpsStatus, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pulse by rememberInfiniteTransition(label = "registrazione").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse),
        label = "pallino",
    )
    val stoppedMs = rememberElapsedMs(stoppedSinceMs ?: 0).takeIf { stoppedSinceMs != null }
    val fixAgeMs = rememberElapsedRealtimeMs().let { now -> gps.fixElapsedMs?.let { now - it } }
    val fresh = fixAgeMs != null && fixAgeMs <= GPS_LOST_MS
    val accuracy = gps.accuracyM?.takeIf { fresh }?.let { " · ±${it.roundToInt()} m" }.orEmpty()
    val recording = StonemarkTheme.colors.recording

    val look = when {
        paused -> Look(Stone300, "In pausa", pulsing = false)
        !gps.enabled -> Look(Amber200, "GPS spento", pulsing = false)
        fixAgeMs == null -> Look(Amber200, "Cerco il GPS…", pulsing = true)
        !fresh -> Look(Amber200, "Segnale GPS perso da ${minutesOrHours(fixAgeMs)}", pulsing = false)
        stoppedMs != null -> Look(Stone300, "Fermo da ${minutesOrHours(stoppedMs)}$accuracy", pulsing = false)
        else -> Look(recording, "In registrazione$accuracy", pulsing = true)
    }
    val openSettings = !paused && !gps.enabled

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = modifier
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(Stone900)
            .then(
                if (openSettings) {
                    Modifier.clickable(onClickLabel = "Apri le impostazioni della posizione") {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = Spacing.m, vertical = Spacing.s),
    ) {
        Box(
            Modifier
                .size(10.dp)
                .alpha(if (look.pulsing) pulse else 1f)
                .background(look.dot, CircleShape),
        )
        Text(look.text, style = MaterialTheme.typography.titleMedium, color = White)
    }
}

private const val PULSE_MS = 900

private const val GPS_LOST_MS = 60_000L
