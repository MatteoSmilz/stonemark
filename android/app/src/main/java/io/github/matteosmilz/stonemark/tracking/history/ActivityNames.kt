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

fun clockTime(ms: Long): String = format("HH:mm", ms)

fun activitySpan(info: ActivityInfo): String {
    val start = format("EEEE d MMMM yyyy, HH:mm", info.startedMs)
    val end = info.endedMs ?: return start
    val sameDay = format("yyyyMMdd", info.startedMs) == format("yyyyMMdd", end)
    return start + "–" + format(if (sameDay) "HH:mm" else "d MMMM, HH:mm", end)
}

fun whenAt(ms: Long): String {
    val today = format("yyyyMMdd", System.currentTimeMillis()) == format("yyyyMMdd", ms)
    return if (today) "alle ${format("HH:mm", ms)}" else "il ${format("d MMMM", ms)} alle ${format("HH:mm", ms)}"
}
