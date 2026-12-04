package io.github.matteosmilz.stonemark.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
