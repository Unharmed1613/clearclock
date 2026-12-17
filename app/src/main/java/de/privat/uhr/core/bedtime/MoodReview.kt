package de.privat.uhr.core.bedtime

import java.time.LocalDate

/** The seven mornings ending [days].last(), oldest first, with the answer of each (1-5) or null. */
data class WeekReview(val days: List<LocalDate>, val values: List<Int?>, val average: Int?)

/** Fewer answers than this give no average. */
private const val MIN_FOR_AVERAGE = 3

fun weekReview(entries: Map<LocalDate, Int>, today: LocalDate): WeekReview {
    val days = (6L downTo 0L).map { today.minusDays(it) }
    val values = days.map { entries[it] }
    val present = values.filterNotNull()
    // Mean rounded half up: 2.5 -> 3.
    val average = if (present.size < MIN_FOR_AVERAGE) null
    else (present.sum() * 2 + present.size) / (present.size * 2)
    return WeekReview(days, values, average)
}
