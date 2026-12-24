package de.privat.uhr.core.alarm

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Nächster Klingelzeitpunkt strikt nach [now].
 * Zeit in einer Sommerzeit-Lücke wird nach vorn verschoben (ZonedDateTime-Regeln),
 * bei doppelter Stunde gilt der frühere Offset – so klingelt der Wecker genau einmal.
 *
 * A repeating alarm skips [daysOff]; a one-time alarm (no [days]) was set on purpose and ignores them.
 */
fun nextTrigger(
    hour: Int,
    minute: Int,
    days: Weekdays,
    now: ZonedDateTime,
    daysOff: DaysOff = DaysOff.NONE,
): ZonedDateTime {
    val today = now.toLocalDate()
    // The week after the last day off always contains a selected day.
    val end = maxOf(today, daysOff.lastDay ?: today).plusDays(7)
    var date = today
    while (date <= end) {
        if (days.isEmpty || (date.dayOfWeek in days && date !in daysOff)) {
            val candidate = triggerOn(date, hour, minute, now.zone)
            if (candidate.isAfter(now)) return candidate
        }
        date = date.plusDays(1)
    }
    error("unreachable: a week always contains a selected day")
}

/** The instant of a local date and time, with the same daylight saving rules as [nextTrigger]. */
fun triggerOn(date: LocalDate, hour: Int, minute: Int, zone: ZoneId): ZonedDateTime =
    ZonedDateTime.of(date, LocalTime.of(hour, minute), zone).withEarlierOffsetAtOverlap()

/**
 * The day a repeating alarm rings again, if [daysOff] drop its next regular ring; null if nothing is dropped.
 */
fun againFrom(hour: Int, minute: Int, days: Weekdays, now: ZonedDateTime, daysOff: DaysOff): LocalDate? {
    val next = nextTrigger(hour, minute, days, now, daysOff)
    return next.toLocalDate().takeIf { next != nextTrigger(hour, minute, days, now) }
}

fun durationUntil(trigger: ZonedDateTime, now: ZonedDateTime): Duration = Duration.between(now, trigger)
