package io.github.matteosmilz.stonemark.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.matteosmilz.stonemark.R

val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)

private fun barlow(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = Barlow,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
)

val StonemarkTypography = Typography(
    displayLarge = barlow(57, 64, FontWeight.Bold),
    displayMedium = barlow(45, 52, FontWeight.Bold),
    displaySmall = barlow(36, 44, FontWeight.Bold),
    headlineLarge = barlow(30, 36, FontWeight.Bold),
    headlineMedium = barlow(26, 32, FontWeight.Bold),
    headlineSmall = barlow(22, 28, FontWeight.Bold),
    titleLarge = barlow(21, 26, FontWeight.Bold),
    titleMedium = barlow(17, 24, FontWeight.SemiBold),
    titleSmall = barlow(15, 20, FontWeight.SemiBold),
    bodyLarge = barlow(17, 24, FontWeight.Normal),
    bodyMedium = barlow(15, 22, FontWeight.Normal),
    bodySmall = barlow(13, 18, FontWeight.Normal),
    labelLarge = barlow(16, 20, FontWeight.SemiBold),
    labelMedium = barlow(13, 16, FontWeight.SemiBold),
    labelSmall = barlow(11, 14, FontWeight.SemiBold),
)

object StatTextStyles {
    val large =
        TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 46.sp, lineHeight = 46.sp)
    val medium =
        TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 28.sp)
    val unit = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
}
