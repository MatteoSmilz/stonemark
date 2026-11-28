package io.github.matteosmilz.stonemark.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ColorPair(val container: Color, val content: Color)

@Immutable
data class ExtendedColors(
    val trail: Color,
    val trailHalo: Color,
    val recording: Color,
    val onRecording: Color,
    val track: Color,
    val plannedRoute: Color,
    val location: Color,
    val difficultyT: ColorPair,
    val difficultyE: ColorPair,
    val difficultyEE: ColorPair,
    val difficultyEEA: ColorPair,
)

val LightExtendedColors = ExtendedColors(
    trail = Cai600,
    trailHalo = White,
    recording = Cai600,
    onRecording = White,
    track = Sky700,
    plannedRoute = Sky600,
    location = Sky600,
    difficultyT = ColorPair(Moss100, Moss800),
    difficultyE = ColorPair(Amber100, Amber800),
    difficultyEE = ColorPair(Cai100, Cai900),
    difficultyEEA = ColorPair(Stone900, White),
)

val DarkExtendedColors = ExtendedColors(
    trail = Cai400,
    trailHalo = Stone950,
    recording = Cai400,
    onRecording = Stone950,
    track = Sky300,
    plannedRoute = Sky200,
    location = Sky400,
    difficultyT = ColorPair(Moss900, Moss200),
    difficultyE = ColorPair(Amber900, Amber200),
    difficultyEE = ColorPair(Cai900, Cai200),
    difficultyEEA = ColorPair(Stone100, Stone950),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
