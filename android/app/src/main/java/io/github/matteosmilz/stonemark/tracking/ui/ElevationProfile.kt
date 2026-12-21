package io.github.matteosmilz.stonemark.tracking.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import uniffi.stonemark_ffi.ProfilePoint

@Composable
internal fun ElevationProfile(
    profile: List<ProfilePoint>,
    modifier: Modifier = Modifier,
    keep: ClosedFloatingPointRange<Double>? = null,
) {
    val colors = MaterialTheme.colorScheme
    val line = StonemarkTheme.colors.track
    val halo = colors.surface
    Column(modifier) {
        Row {
            Text(
                "Profilo altimetrico",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (profile.size >= 2) {
                Text(
                    "${meters(profile.first().eleM)} → ${meters(profile.last().eleM)} m",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (profile.size < 2) {
            Text(
                "Il profilo compare dopo i primi metri",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.l),
            )
            return@Column
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(PROFILE_HEIGHT)
                .padding(top = Spacing.s)
                .semantics { contentDescription = "Profilo altimetrico" },
        ) {
            val dot = DOT_RADIUS.toPx()
            val distance = profile.last().distanceM.coerceAtLeast(1.0)
            val low = profile.minOf { it.eleM }
            val high = profile.maxOf { it.eleM }
            val range = (high - low).coerceAtLeast(MIN_RANGE_M)
            val bottom = (low + high) / 2 - range / 2
            fun x(p: ProfilePoint) = dot + (p.distanceM / distance * (size.width - 2 * dot)).toFloat()
            fun y(p: ProfilePoint) = dot + ((1 - (p.eleM - bottom) / range) * (size.height - 2 * dot)).toFloat()

            val outline = Path()
            val area = Path()
            profile.forEachIndexed { index, point ->
                if (index == 0) {
                    outline.moveTo(x(point), y(point))
                    area.moveTo(x(point), size.height)
                }
                outline.lineTo(x(point), y(point))
                area.lineTo(x(point), y(point))
            }
            area.lineTo(x(profile.last()), size.height)
            area.close()

            if (keep == null) {
                drawPath(area, line.copy(alpha = AREA_ALPHA))
                drawPath(
                    outline,
                    line,
                    style = Stroke(LINE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val here = Offset(x(profile.last()), y(profile.last()))
                drawCircle(halo, radius = dot + 2.dp.toPx(), center = here)
                drawCircle(line, radius = dot, center = here)
            } else {
                val removed = colors.outline
                drawPath(area, removed.copy(alpha = AREA_ALPHA))
                drawPath(
                    outline,
                    removed,
                    style = Stroke(LINE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val left = dot + (keep.start / distance * (size.width - 2 * dot)).toFloat()
                val right = dot + (keep.endInclusive / distance * (size.width - 2 * dot)).toFloat()
                clipRect(left = left, right = right) {
                    drawPath(area, line.copy(alpha = AREA_ALPHA))
                    drawPath(
                        outline,
                        line,
                        style = Stroke(LINE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

private val PROFILE_HEIGHT = 96.dp
private val DOT_RADIUS = 5.dp
private val LINE_WIDTH = 2.5.dp
private const val AREA_ALPHA = 0.15f

private const val MIN_RANGE_M = 50.0
