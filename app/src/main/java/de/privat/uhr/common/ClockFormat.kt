package de.privat.uhr.common

import de.privat.uhr.core.format.ClockWithSeconds
import de.privat.uhr.core.format.clock12hPattern
import de.privat.uhr.core.format.clockWithSeconds
import de.privat.uhr.core.format.withLocalDigits
import android.content.Context
import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import android.text.format.DateFormat
import de.privat.uhr.core.alarm.DateSpan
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

/**
 * Short weekday and date in the locale's order, e.g. "Mon, Jan 5" or "Mo., 5. Jan.", with the year where the month
 * alone could mean another one.
 */
fun formatDayDate(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val locale = Locale.getDefault()
    val pattern = DateFormat.getBestDateTimePattern(locale, if (needsYear(date, today)) "yEEEMMMd" else "EEEMMMd")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale)).withLocalDigits(locale)
}

/** A single day like [formatDayDate], or a range in the locale's form, e.g. "Dec 24 – 26" or "24. Dez. – 1. Jan.". */
fun formatSpan(span: DateSpan, today: LocalDate = LocalDate.now()): String {
    if (span.first == span.last) return formatDayDate(span.first, today)
    val locale = Locale.getDefault()
    if (span.first.year != span.last.year && !needsYear(span.last, today)) {
        // ICU would add both years to a range across New Year; the two dates are clear without them.
        val f = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)
        return "${span.first.format(f)} – ${span.last.format(f)}".withLocalDigits(locale)
    }
    val format = DateIntervalFormat.getInstance(if (needsYear(span.last, today)) "yMMMd" else "MMMd", locale)
    format.timeZone = TimeZone.GMT_ZONE
    return format.format(DateInterval(span.first.toEpochDay() * DAY_MS, span.last.toEpochDay() * DAY_MS)).withLocalDigits(locale)
}

private const val DAY_MS = 86_400_000L

private fun needsYear(date: LocalDate, today: LocalDate): Boolean = date >= today.plusMonths(11)

fun formatClockMillis(context: Context, epochMillis: Long): String {
    val t = java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault())
    return formatClock(context, t.hour, t.minute)
}
