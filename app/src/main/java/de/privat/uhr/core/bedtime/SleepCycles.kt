package de.privat.uhr.core.bedtime

import java.time.LocalTime

/** Average length of one sleep cycle. */
const val CYCLE_MINUTES = 90
/** Time to fall asleep, added before the first cycle. */
const val FALL_ASLEEP_MINUTES = 15

/** Cycles behind [bedtimesFor], in its order: 9 h, 7.5 h, 6 h of sleep. */
val BEDTIME_CYCLES = listOf(6, 5, 4)
/** Cycles behind [wakeTimesFrom], in its order: 6 h, 7.5 h, 9 h of sleep. */
val WAKE_CYCLES = listOf(4, 5, 6)

/** Bedtimes that end a whole number of cycles at [wake], earliest first; wraps at midnight. */
fun bedtimesFor(wake: LocalTime): List<LocalTime> =
    BEDTIME_CYCLES.map { wake.minusMinutes((it * CYCLE_MINUTES + FALL_ASLEEP_MINUTES).toLong()) }

/** Wake times for going to bed at [now], earliest first; wraps at midnight. */
fun wakeTimesFrom(now: LocalTime): List<LocalTime> =
    WAKE_CYCLES.map { now.plusMinutes((it * CYCLE_MINUTES + FALL_ASLEEP_MINUTES).toLong()) }
