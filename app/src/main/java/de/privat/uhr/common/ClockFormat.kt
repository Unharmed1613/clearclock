package de.privat.uhr.common

import de.privat.uhr.core.format.clock12hPattern
import de.privat.uhr.core.format.withLocalDigits
import android.content.Context
import android.text.format.DateFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun is24h(context: Context): Boolean = DateFormat.is24HourFormat(context)

/** Uhrzeit passend zur Systemeinstellung (24 h oder 12 h mit AM/PM). */
fun formatClock(context: Context, hour: Int, minute: Int): String {
    val locale = Locale.getDefault()
    val pattern = if (is24h(context)) "HH:mm" else clock12hPattern(locale)
    return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(pattern, locale)).withLocalDigits(locale)
}

fun formatClockMillis(context: Context, epochMillis: Long): String {
    val t = java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault())
    return formatClock(context, t.hour, t.minute)
}
