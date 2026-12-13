package de.privat.uhr.core.alarm

import java.time.Duration
import java.time.ZonedDateTime

sealed interface MissedDecision {
    data object RingNow : MissedDecision
    data object NotifyMissed : MissedDecision
}

/** Verpasster Wecker: bis [graceMinutes] überfällig → nachklingeln, sonst nur benachrichtigen. */
fun decideMissed(scheduled: ZonedDateTime, now: ZonedDateTime, graceMinutes: Long = 30): MissedDecision =
    if (Duration.between(scheduled, now) <= Duration.ofMinutes(graceMinutes)) MissedDecision.RingNow
    else MissedDecision.NotifyMissed
