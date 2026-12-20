package io.github.matteosmilz.stonemark.tracking.history

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import uniffi.stonemark_ffi.ActivityInfo

fun activityTitle(info: ActivityInfo): String = info.name ?: defaultTitle(info.startedMs)

fun defaultTitle(startedMs: Long): String {
    val pattern = if (isThisYear(startedMs)) "EEEE d MMMM" else "EEEE d MMMM yyyy"
    return "Escursione di " + format(pattern, startedMs)
}

fun activityMoment(startedMs: Long): String = format("EEE d MMM, HH:mm", startedMs)

fun monthTitle(startedMs: Long): String =
    format("MMMM yyyy", startedMs).replaceFirstChar { it.titlecase(Locale.ITALIAN) }

private fun format(pattern: String, ms: Long): String = SimpleDateFormat(pattern, Locale.ITALIAN).format(Date(ms))

private fun isThisYear(ms: Long): Boolean {
    val year = Calendar.getInstance().get(Calendar.YEAR)
    return Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.YEAR) == year
}
