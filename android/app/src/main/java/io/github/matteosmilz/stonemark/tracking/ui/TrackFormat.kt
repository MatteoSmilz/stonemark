package io.github.matteosmilz.stonemark.tracking.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.delay

@Composable
internal fun rememberElapsedMs(startedMs: Long): Long {
    val now by produceState(System.currentTimeMillis(), startedMs) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000 - value % 1000)
        }
    }
    return (now - startedMs).coerceAtLeast(0)
}

@Composable
internal fun rememberElapsedRealtimeMs(): Long {
    val now by produceState(SystemClock.elapsedRealtime()) {
        while (true) {
            delay(1000)
            value = SystemClock.elapsedRealtime()
        }
    }
    return now
}

internal fun clock(ms: Long): String {
    val seconds = ms / 1000
    return String.format(Locale.ITALIAN, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}

internal fun hoursMinutes(ms: Long): String {
    val minutes = ms / 60_000
    return String.format(Locale.ITALIAN, "%d:%02d", minutes / 60, minutes % 60)
}

internal fun kilometers(meters: Double): String = if (meters <
    100_000
) {
    String.format(Locale.ITALIAN, "%.1f", meters / 1000)
} else {
    (meters / 1000).roundToLong().toString()
}

internal fun meters(value: Double?): String = value?.roundToLong()?.toString() ?: NONE

internal fun speed(distanceM: Double, movingMs: Long): String =
    if (movingMs < 60_000) NONE else String.format(Locale.ITALIAN, "%.1f", distanceM / 1000 / (movingMs / 3_600_000.0))

internal fun minutesOrHours(ms: Long): String = if (ms < 3_600_000) "${ms / 60_000} min" else "${hoursMinutes(ms)} h"

internal fun splitTime(ms: Long): String {
    if (ms >= 3_600_000) return clock(ms)
    val seconds = ms / 1000
    return String.format(Locale.ITALIAN, "%d:%02d", seconds / 60, seconds % 60)
}

internal const val NONE = "—"
