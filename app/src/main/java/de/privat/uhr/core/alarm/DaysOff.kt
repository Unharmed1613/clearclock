package de.privat.uhr.core.alarm

import java.time.LocalDate

/** Consecutive days off; the first and the last day are both included. */
data class DateSpan(val first: LocalDate, val last: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = date >= first && date <= last
}

/** All days off. Repeating alarms stay silent on them; overlapping spans simply add up. */
data class DaysOff(val spans: List<DateSpan>) {
    operator fun contains(date: LocalDate): Boolean = spans.any { date in it }

    /** The last day of all spans; null without any. A search for the next ring has to look beyond it. */
    val lastDay: LocalDate? get() = spans.maxOfOrNull { it.last }

    companion object {
        val NONE = DaysOff(emptyList())
    }
}
