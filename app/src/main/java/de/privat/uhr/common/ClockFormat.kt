package de.privat.uhr.common

import de.privat.uhr.core.format.ClockWithSeconds
import de.privat.uhr.core.format.clock12hPattern
import de.privat.uhr.core.format.clockWithSeconds
import de.privat.uhr.core.format.withLocalDigits
import android.content.Context
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun is24h(context: Context): Boolean = DateFormat.is24HourFormat(context)

/** Uhrzeit passend zur Systemeinstellung (24 h oder 12 h mit AM/PM). */
fun formatClock(context: Context, hour: Int, minute: Int): String {
    val locale = Locale.getDefault()
    return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(clockPattern(context, locale), locale)).withLocalDigits(locale)
}

/** Like [formatClock], with the seconds as a part of their own. */
fun formatClockWithSeconds(context: Context, time: LocalTime): ClockWithSeconds {
    val locale = Locale.getDefault()
    return clockWithSeconds(time, clockPattern(context, locale), locale)
}

private fun clockPattern(context: Context, locale: Locale): String = if (is24h(context)) "HH:mm" else clock12hPattern(locale)

/** Short weekday and date in the locale's order, e.g. "Mon, Jan 5" or "Mo., 5. Jan.". */
fun formatDayDate(date: LocalDate): String {
    val locale = Locale.getDefault()
    val pattern = DateFormat.getBestDateTimePattern(locale, "EEEMMMd")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale)).withLocalDigits(locale)
}

fun formatClockMillis(context: Context, epochMillis: Long): String {
    val t = java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault())
    return formatClock(context, t.hour, t.minute)
}
