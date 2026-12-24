package de.privat.uhr.core.bedtime

import de.privat.uhr.core.alarm.DaysOff
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/** Lead times offered for each reminder stage, in minutes. */
val REMINDER_CHOICES = listOf(15, 30, 45, 60, 90, 120)

/** The seven nights, keyed by their evening, starting on the locale's first day of the week. */
fun nightOrder(firstDayOfWeek: DayOfWeek): List<DayOfWeek> = (0L..6L).map { firstDayOfWeek.plus(it) }

/** The weekday whose morning ends the night that starts on [evening]. */
fun morningOf(evening: DayOfWeek): DayOfWeek = evening.plus(1)

/** Time in bed by the clock; equal times count as a full day. DST shifts are ignored for display. */
fun sleepDuration(times: NightTimes): Duration {
    val minutes = Math.floorMod(
        times.wake.toSecondOfDay() / 60 - times.bed.toSecondOfDay() / 60,
        24 * 60,
    )
    return Duration.ofMinutes(if (minutes == 0) 24L * 60 else minutes.toLong())
}

/** Times picked for one night; the default itself is stored as "no own times", so it keeps following the default. */
fun ownTimes(picked: NightTimes, default: NightTimes): NightTimes? = picked.takeUnless { it == default }

fun BedtimeConfig.isChanged(evening: DayOfWeek): Boolean = nights[evening]?.own != null

/** Bedtime and alarm both switched off for that night. */
fun BedtimeConfig.isOff(evening: DayOfWeek): Boolean = nights[evening]?.let { !it.bedOn && !it.alarmOn } ?: false

/** The pause date while it still lies ahead; null without a pause or once its morning has come. */
fun BedtimeConfig.activePause(today: LocalDate): LocalDate? = pauseUntil?.takeIf { today.isBefore(it) }

/** A pause date is the first morning with an alarm again, so it must lie after today. */
fun isSelectablePauseDate(date: LocalDate, today: LocalDate): Boolean = date.isAfter(today)

data class BedtimeCardInfo(
    val wake: ZonedDateTime?,
    val pausedUntil: LocalDate?,
    /** The morning the alarm rings again, if days off drop its next regular ring (after a pause, if any). */
    val againFrom: LocalDate? = null,
)

/** What the bedtime card in the alarm tab shows: the next wake-up (after a pause, if any) and the pause. */
fun BedtimeConfig.cardInfo(now: ZonedDateTime): BedtimeCardInfo {
    val wake = nextWake(now)
    val regular = copy(wakeDaysOff = DaysOff.NONE).nextWake(now)
    return BedtimeCardInfo(wake, activePause(now.toLocalDate()), wake?.toLocalDate()?.takeIf { wake != regular })
}
