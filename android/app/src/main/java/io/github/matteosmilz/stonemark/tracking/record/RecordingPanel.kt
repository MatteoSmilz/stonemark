package io.github.matteosmilz.stonemark.tracking.record

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.tracking.ui.ElevationProfile
import io.github.matteosmilz.stonemark.tracking.ui.NONE
import io.github.matteosmilz.stonemark.tracking.ui.SourceChip
import io.github.matteosmilz.stonemark.tracking.ui.StatCard
import io.github.matteosmilz.stonemark.tracking.ui.clock
import io.github.matteosmilz.stonemark.tracking.ui.hoursMinutes
import io.github.matteosmilz.stonemark.tracking.ui.kilometers
import io.github.matteosmilz.stonemark.tracking.ui.meters
import io.github.matteosmilz.stonemark.tracking.ui.rememberElapsedMs
import io.github.matteosmilz.stonemark.tracking.ui.speed
import io.github.matteosmilz.stonemark.ui.theme.BottomSheetShape
import io.github.matteosmilz.stonemark.ui.theme.Spacing

@Composable
fun RecordingPanel(
    state: RecordingState.Active,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var dragged by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { DRAG_THRESHOLD.toPx() }
    val elapsedMs = rememberElapsedMs(state.startedMs)
    val stats = state.summary.stats
    val distance = if (state.summary.track.isEmpty()) NONE else kilometers(stats.distanceM)

    Surface(shape = BottomSheetShape, shadowElevation = 8.dp, modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            modifier = Modifier
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragged > threshold) expanded = false
                            if (dragged < -threshold) expanded = true
                            dragged = 0f
                        },
                        onDragCancel = { dragged = 0f },
                        onVerticalDrag = { _, amount -> dragged += amount },
                    )
                }
                .navigationBarsPadding()
                .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l)
                .animateContentSize(),
        ) {
            Handle(expanded, onToggle = { expanded = !expanded })
            if (expanded) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatCard(clock(elapsedMs), "", "Tempo", Modifier.weight(1f))
                    StatCard(distance, "km", "Distanza", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatCard(
                        meters(stats.gainM.takeIf { distance != NONE }),
                        "m",
                        "Salita",
                        Modifier.weight(1f),
                    )
                    StatCard(
                        meters(stats.currentEleM),
                        "m",
                        "Quota",
                        Modifier.weight(1f),
                        chip = stats.currentSource?.let { source -> { SourceChip(source) } },
                    )
                }
                Text(
                    listOf(
                        "Discesa ${meters(stats.lossM)} m",
                        "In movimento ${hoursMinutes(stats.movingMs)}",
                        speed(stats.distanceM, stats.movingMs).let {
                            if (it ==
                                NONE
                            ) {
                                "Media $it"
                            } else {
                                "Media $it km/h"
                            }
                        },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ElevationProfile(state.summary.profile)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatCard(clock(elapsedMs), "", "Tempo", Modifier.weight(1.3f), compact = true)
                    StatCard(distance, "km", "Distanza", Modifier.weight(1f), compact = true)
                    StatCard(
                        meters(stats.gainM.takeIf { distance != NONE }),
                        "m",
                        "Salita",
                        Modifier.weight(1f),
                        compact = true,
                    )
                }
            }
            RecordingControls(state.paused, onPause, onResume, onFinish)
        }
    }
}

@Composable
private fun Handle(expanded: Boolean, onToggle: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(HANDLE_AREA)
            .clickable(onClickLabel = if (expanded) "Riduci il pannello" else "Apri il pannello", onClick = onToggle),
    ) {
        Box(Modifier.size(width = 40.dp, height = 4.dp).background(MaterialTheme.colorScheme.outline, CircleShape))
    }
}

private val HANDLE_AREA = 28.dp
private val DRAG_THRESHOLD = 40.dp
