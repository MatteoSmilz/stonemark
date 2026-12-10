package io.github.matteosmilz.stonemark.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val KB = 1024.0
private const val MB = KB * 1024
private const val GB = MB * 1024

fun formatBytes(bytes: Long): String = when {
    bytes >= GB -> String.format(Locale.ITALIAN, "%.1f GB", bytes / GB)
    bytes >= 10 * MB -> "${(bytes / MB).toLong()} MB"
    bytes >= MB -> String.format(Locale.ITALIAN, "%.1f MB", bytes / MB)
    else -> "${(bytes / KB).toLong()} kB"
}

fun formatDay(epochSeconds: Long): String =
    SimpleDateFormat("d MMM", Locale.ITALIAN).format(Date(epochSeconds * 1000))

fun formatVersionDate(version: String): String = try {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ITALIAN).parse(version.take(10)) ?: return version
    SimpleDateFormat("d MMMM", Locale.ITALIAN).format(date)
} catch (_: java.text.ParseException) {
    version
}

fun formatDistance(meters: Float): String = when {
    meters < 1000 -> "${(meters / 10).roundToInt() * 10} m"
    meters < 10_000 -> String.format(Locale.ITALIAN, "%.1f km", meters / 1000)
    else -> "${(meters / 1000).roundToInt()} km"
}

fun compassDirection(bearing: Float): String {
    val index = (((bearing + 360f + 22.5f) % 360f) / 45f).toInt() % 8
    return listOf("nord", "nord-est", "est", "sud-est", "sud", "sud-ovest", "ovest", "nord-ovest")[index]
}

fun formatElevation(meters: Long): String = String.format(Locale.ITALIAN, "%,d m", meters)
