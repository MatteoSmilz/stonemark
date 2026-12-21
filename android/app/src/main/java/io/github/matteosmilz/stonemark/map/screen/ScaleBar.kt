package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun ScaleBar(latitude: Double, zoom: Double, modifier: Modifier = Modifier) {
    val metersPerDp = metersPerDp(latitude, zoom)
    val meters = roundDistance(metersPerDp * MAX_WIDTH_DP)
    val color = MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.Bottom, modifier = modifier) {
        Box(
            Modifier
                .width((meters / metersPerDp).dp)
                .height(TICK_HEIGHT)
                .drawBehind {
                    val stroke = STROKE.toPx()
                    val y = size.height - stroke / 2
                    drawLine(color, Offset(0f, y), Offset(size.width, y), stroke)
                    drawLine(color, Offset(stroke / 2, 0f), Offset(stroke / 2, size.height), stroke)
                    drawLine(
                        color,
                        Offset(size.width - stroke / 2, 0f),
                        Offset(size.width - stroke / 2, size.height),
                        stroke,
                    )
                },
        )
        Spacer(Modifier.width(Spacing.s))
        Text(distanceLabel(meters), style = MapText.label(MaterialTheme.typography.labelLarge))
    }
}

internal fun metersPerDp(latitude: Double, zoom: Double): Double =
    EARTH_CIRCUMFERENCE_M * cos(Math.toRadians(latitude)) / (WORLD_SIZE_DP * 2.0.pow(zoom))

internal fun roundDistance(max: Double): Double {
    val power = 10.0.pow(floor(log10(max)))
    val leading = max / power
    val round = when {
        leading >= 5 -> 5.0
        leading >= 2 -> 2.0
        else -> 1.0
    }
    return round * power
}

internal fun distanceLabel(meters: Double): String =
    if (meters >= 1000) "${(meters / 1000).toInt()} km" else "${meters.toInt()} m"

private const val EARTH_CIRCUMFERENCE_M = 40_075_016.686
private const val WORLD_SIZE_DP = 512.0
private const val MAX_WIDTH_DP = 100.0
private val TICK_HEIGHT = 8.dp
private val STROKE = 2.dp
