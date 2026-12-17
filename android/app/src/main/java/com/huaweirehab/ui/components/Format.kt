package com.huaweirehab.ui.components

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Spanish = Locale("es", "ES")

// 83_000 -> "1:23"
fun formatClock(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

// 2_430 -> "2,4 s"
fun formatSeconds(ms: Long?, decimals: Int = 1): String =
    if (ms == null) "—" else "%.${decimals}f s".format(Spanish, ms / 1000f)

fun formatPercent(value: Float?): String =
    if (value == null) "—" else "${(value * 100).toInt()} %"

fun formatDecimal(value: Float, decimals: Int = 1): String = "%.${decimals}f".format(Spanish, value)

// "Hoy, 10:42" / "Ayer, 18:03" / "12 nov, 09:15"
fun formatSessionDate(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val time = SimpleDateFormat("HH:mm", Spanish).format(Date(epochMs))
    val day = dayDiff(epochMs, nowMs)
    return when (day) {
        0 -> "Hoy, $time"
        1 -> "Ayer, $time"
        else -> SimpleDateFormat("d MMM, HH:mm", Spanish).format(Date(epochMs))
    }
}

// "sábado, 15 de noviembre"
fun formatLongDate(epochMs: Long): String =
    SimpleDateFormat("EEEE, d 'de' MMMM", Spanish).format(Date(epochMs))
        .replaceFirstChar { it.uppercase(Spanish) }

// Inicial del día de la semana: "L", "M", "X", ...
fun weekdayInitial(epochMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "L"
        Calendar.TUESDAY -> "M"
        Calendar.WEDNESDAY -> "X"
        Calendar.THURSDAY -> "J"
        Calendar.FRIDAY -> "V"
        Calendar.SATURDAY -> "S"
        else -> "D"
    }
}

fun startOfDay(epochMs: Long): Long = Calendar.getInstance().apply {
    timeInMillis = epochMs
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun dayDiff(epochMs: Long, nowMs: Long): Int =
    ((startOfDay(nowMs) - startOfDay(epochMs)) / 86_400_000L).toInt()

fun greetingFor(epochMs: Long): String {
    val hour = Calendar.getInstance().apply { timeInMillis = epochMs }.get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "¡Buenos días!"
        in 12..18 -> "¡Buenas tardes!"
        else -> "¡Buenas noches!"
    }
}

fun scoreLabel(score: Int): String = when {
    score >= 90 -> "¡Excelente!"
    score >= 75 -> "¡Muy bien!"
    score >= 50 -> "Buen trabajo"
    score > 0 -> "Sigue practicando"
    else -> "Sin datos"
}
