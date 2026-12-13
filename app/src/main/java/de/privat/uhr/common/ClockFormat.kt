package de.privat.uhr.common

import android.content.Context
import android.text.format.DateFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun is24h(context: Context): Boolean = DateFormat.is24HourFormat(context)

/** Uhrzeit passend zur Systemeinstellung (24 h oder 12 h mit AM/PM). */
fun formatClock(context: Context, hour: Int, minute: Int): String {
    val pattern = if (is24h(context)) "HH:mm" else "h:mm a"
    return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

fun formatClockMillis(context: Context, epochMillis: Long): String {
    val t = java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault())
    return formatClock(context, t.hour, t.minute)
}
