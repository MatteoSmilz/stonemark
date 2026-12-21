package io.github.matteosmilz.stonemark.tracking.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.tracking.ui.ElevationProfile
import io.github.matteosmilz.stonemark.tracking.ui.NONE
import io.github.matteosmilz.stonemark.tracking.ui.StatCard
import io.github.matteosmilz.stonemark.tracking.ui.hoursMinutes
import io.github.matteosmilz.stonemark.tracking.ui.kilometers
import io.github.matteosmilz.stonemark.tracking.ui.meters
import io.github.matteosmilz.stonemark.tracking.ui.minutesOrHours
import io.github.matteosmilz.stonemark.tracking.ui.speed
import io.github.matteosmilz.stonemark.tracking.ui.splitTime
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import kotlin.math.roundToInt
import uniffi.stonemark_ffi.ActivityInfo
import uniffi.stonemark_ffi.ActivityInsights
import uniffi.stonemark_ffi.ActivityStats
import uniffi.stonemark_ffi.ActivitySummary
import uniffi.stonemark_ffi.Split

@Composable
internal fun ActivityDetails(
    info: ActivityInfo,
    summary: ActivitySummary,
    places: ActivityPlaces?,
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stats = summary.stats
    val insights = summary.insights
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(Spacing.l),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(
                activitySpan(info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            places?.route()?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                StatCard(kilometers(stats.distanceM), "km", "Distanza", Modifier.weight(1f))
                StatCard(meters(stats.gainM), "m", "Salita", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                StatCard(hoursMinutes(stats.movingMs), "h", "In movimento", Modifier.weight(1f))
                StatCard(hoursMinutes(stats.totalMs), "h", "Tempo totale", Modifier.weight(1f))
            }
        }
        Section("Salita e discesa") {
            Fact("Velocità di salita", rate(insights.ascentRate))
            Fact("Velocità di discesa", rate(insights.descentRate))
            steepest(insights.steepestAscent, insights.steepestDescent)?.let { Fact("Pendenza massima", it) }
            Fact("Discesa", "${meters(stats.lossM)} m")
            insights.highest?.let { highest ->
                val name = places?.highest?.name?.let { " · $it" }.orEmpty()
                Fact("Punto più alto", "${meters(highest.eleM)} m alle ${clockTime(highest.timeMs)}$name")
            }
            if (stats.minEleM != null && stats.maxEleM != null) {
                Fact("Quote", "da ${meters(stats.minEleM)} a ${meters(stats.maxEleM)} m")
            }
        }
        Section("Tempi") {
            Fact(
                "Soste",
                if (insights.stops == 0u) "nessuna" else "${insights.stops} · ${minutesOrHours(insights.stoppedMs)}",
            )
            if (insights.pausedMs > 0) Fact("Pause", minutesOrHours(insights.pausedMs))
            Fact("Velocità media", speed(stats.distanceM, stats.movingMs).let { if (it == NONE) it else "$it km/h" })
            insights.standardMs?.let { Fact("Tempo dei cartelli", standard(it, stats)) }
        }
        ElevationProfile(summary.profile, selected = selected, onSelect = onSelect)
        if (insights.splits.size >= 2) {
            Section("Parziali") { Splits(insights.splits) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun Fact(name: String, value: String) {
    Row {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.55f))
    }
}

@Composable
private fun Splits(splits: List<Split>) {
    val colors = MaterialTheme.colorScheme
    Column {
        splits.forEachIndexed { index, split ->
            if (index > 0) HorizontalDivider(color = colors.outlineVariant)
            Row(Modifier.padding(vertical = Spacing.s)) {
                Text(
                    if (split.distanceM >= 1000.0) "${index + 1} km" else "${kilometers(split.distanceM)} km",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.width(72.dp),
                )
                Text(
                    splitTime(split.movingMs),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    elevationChange(split.eleChangeM),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun rate(value: Double?): String = value?.let { "${meters(it)} m/h" } ?: NONE

private fun elevationChange(meters: Double?): String = when {
    meters == null -> NONE
    meters >= 0.5 -> "↑ ${meters(meters)} m"
    meters <= -0.5 -> "↓ ${meters(-meters)} m"
    else -> "in piano"
}

private fun standard(standardMs: Long, stats: ActivityStats): String {
    val percent = ((standardMs - stats.movingMs) * 100.0 / standardMs).roundToInt()
    val comparison = when {
        percent >= 5 -> "più veloce del $percent%"
        percent <= -5 -> "più lento del ${-percent}%"
        else -> "in linea"
    }
    return "${hoursMinutes(standardMs)} h · $comparison"
}

private fun steepest(ascent: Double?, descent: Double?): String? = listOfNotNull(
    ascent?.let { "${it.roundToInt()}% in salita" },
    descent?.let { "${it.roundToInt()}% in discesa" },
).joinToString(" · ").ifEmpty { null }
