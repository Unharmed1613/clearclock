package de.privat.uhr.core.format

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A time split around its seconds, so they can be drawn differently: "2:06", ":05", " PM". */
data class ClockWithSeconds(val upToMinutes: String, val seconds: String, val rest: String)

/** Formats [time] with [minutePattern], a pattern without seconds, and puts the seconds right after the minutes. */
fun clockWithSeconds(time: LocalTime, minutePattern: String, locale: Locale = Locale.getDefault()): ClockWithSeconds {
    fun part(pattern: String) =
        if (pattern.isEmpty()) "" else time.format(DateTimeFormatter.ofPattern(pattern, locale)).withLocalDigits(locale)
    val end = minutePattern.indexOf("mm") + 2
    return ClockWithSeconds(part(minutePattern.substring(0, end)), part(":ss"), part(minutePattern.substring(end)))
}
