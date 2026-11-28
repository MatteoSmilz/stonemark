package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme

@Composable
fun CompassNeedle(rotation: Float, modifier: Modifier = Modifier, north: Color = StonemarkTheme.colors.trail) {
    val south = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(NEEDLE_SIZE).rotate(-rotation)) {
        val center = size.width / 2
        val half = size.width * NEEDLE_WIDTH
        val northPath = Path().apply {
            moveTo(center, 0f)
            lineTo(center + half, center)
            lineTo(center - half, center)
            close()
        }
        val southPath = Path().apply {
            moveTo(center, size.height)
            lineTo(center + half, center)
            lineTo(center - half, center)
            close()
        }
        drawPath(northPath, north)
        drawPath(southPath, south)
    }
}

@Composable
fun CompassButton(bearing: Double, onClick: () -> Unit, modifier: Modifier = Modifier) {
    MapButton(onClick, description = "Nord in alto", modifier = modifier) {
        CompassNeedle(bearing.toFloat())
    }
}

fun isRotated(bearing: Double): Boolean = bearing > ROTATED_DEGREES && bearing < 360 - ROTATED_DEGREES

private val NEEDLE_SIZE = 24.dp
private const val NEEDLE_WIDTH = 0.18f
private const val ROTATED_DEGREES = 1.0
