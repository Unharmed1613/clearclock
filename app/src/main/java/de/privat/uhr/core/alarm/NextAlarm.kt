package de.privat.uhr.core.alarm

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Nächster Klingelzeitpunkt strikt nach [now].
 * Zeit in einer Sommerzeit-Lücke wird nach vorn verschoben (ZonedDateTime-Regeln),
 * bei doppelter Stunde gilt der frühere Offset – so klingelt der Wecker genau einmal.
 */
fun nextTrigger(hour: Int, minute: Int, days: Weekdays, now: ZonedDateTime): ZonedDateTime {
    val time = LocalTime.of(hour, minute)
    for (offset in 0L..7L) {
        val date = now.toLocalDate().plusDays(offset)
        if (!days.isEmpty && date.dayOfWeek !in days) continue
        val candidate = ZonedDateTime.of(date, time, now.zone).withEarlierOffsetAtOverlap()
        if (candidate.isAfter(now)) return candidate
    }
    error("unreachable: a week always contains a selected day")
}

fun durationUntil(trigger: ZonedDateTime, now: ZonedDateTime): Duration = Duration.between(now, trigger)
