package de.privat.uhr.core.bedtime

import de.privat.uhr.core.alarm.DaysOff
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class NightTimes(val bed: LocalTime, val wake: LocalTime)

data class NightSetting(
    val bedOn: Boolean = true,
    val alarmOn: Boolean = true,
    val own: NightTimes? = null,
)

data class DisplayEffects(
    val grayscale: Boolean = false,
    val dimWallpaper: Boolean = false,
    val darkTheme: Boolean = false,
    val aodOff: Boolean = false,
)

data class BedtimeConfig(
    val enabled: Boolean = false,
    val default: NightTimes = NightTimes(LocalTime.of(23, 0), LocalTime.of(7, 0)),
    /** Key = the evening's weekday. */
    val nights: Map<DayOfWeek, NightSetting> = DayOfWeek.entries.associateWith { NightSetting() },
    /** Minutes before bed time; null = off. */
    val reminder1Minutes: Int? = 60,
    val reminder2Minutes: Int? = 15,
    val dnd: Boolean = true,
    val effects: DisplayEffects = DisplayEffects(),
    /** First morning with alarm again. */
    val pauseUntil: LocalDate? = null,
    /** Evening of the skipped night. */
    val skipped: LocalDate? = null,
    /** "Start now" instant; belongs to [eveningForStartNow] of that instant. */
    val startedEarlyAt: ZonedDateTime? = null,
    val endedByHand: LocalDate? = null,
    /** Minutes the mode starts before bed time (one of [MODE_LEAD_CHOICES]); 0 = at bed time. */
    val modeLeadMinutes: Int = 0,
    /** Light on the screen before the bedtime wake-up alarm. */
    val sunrise: Boolean = false,
    /** Length of the sunrise, one of [SUNRISE_CHOICES]. */
    val sunriseMinutes: Int = DEFAULT_SUNRISE_MINUTES,
    /** Wake time whose sunrise was already started or skipped; never a second one for it. */
    val sunriseHandledWake: ZonedDateTime? = null,
    /** Ask "How do you feel right now?" after the bedtime wake-up alarm. */
    val askMood: Boolean = true,
    /**
     * Mornings without the wake-up alarm; empty if that alarm rings on days off. Only the wake-up alarm and its sunrise
     * follow it, reminders and the mode do not. Not a bedtime setting: BedtimeRepository fills it in on every load.
     */
    val wakeDaysOff: DaysOff = DaysOff.NONE,
)

/** Sunrise lengths offered, in minutes before the wake time. */
val SUNRISE_CHOICES = listOf(10, 15, 20, 30)
const val DEFAULT_SUNRISE_MINUTES = 15

/** Lead times offered for the start of the mode, in minutes before bed time. */
val MODE_LEAD_CHOICES = listOf(0, 15, 30, 60, 120)
private const val MAX_MODE_LEAD = 120

/**
 * One night. [bedAt] is the real bed time (reminders, texts); the mode runs from [modeAt] (bed time minus the lead,
 * never before the previous night's wake time) until [wakeAt].
 */
data class NightWindow(
    val evening: LocalDate,
    val bedAt: ZonedDateTime,
    val wakeAt: ZonedDateTime,
    val modeAt: ZonedDateTime = bedAt,
)

data class BedtimeEvents(
    val reminder1: ZonedDateTime?,
    val reminder2: ZonedDateTime?,
    val start: ZonedDateTime?,
    val end: ZonedDateTime?,
    /** Reminder stage (1 or 2) due at the same instant as [start]: the start shows it first instead of its own event. */
    val startReminder: Int? = null,
)

private val NOON = LocalTime.NOON
private const val LATE_REMINDER_LIMIT_MILLIS = 5 * 60_000L

private fun setting(config: BedtimeConfig, evening: LocalDate): NightSetting =
    config.nights[evening.dayOfWeek] ?: NightSetting()

fun BedtimeConfig.timesFor(evening: LocalDate): NightTimes =
    setting(this, evening).own ?: default

/**
 * Night that starts on [evening]. A bed time before noon lies after midnight (evening + 1).
 * Times go through ZonedDateTime like core/alarm/nextTrigger: gap moves forward, overlap uses the earlier offset.
 */
fun BedtimeConfig.window(evening: LocalDate, zone: ZoneId): NightWindow {
    val night = bedAndWake(evening, zone)
    val lead = effectiveModeLead()
    if (lead == 0) return night
    val previousWake = bedAndWake(evening.minusDays(1), zone).wakeAt
    var modeAt = night.bedAt.minusMinutes(lead.toLong())
    // Only absurd schedules get here: the mode never starts before the previous night has ended.
    if (!modeAt.isAfter(previousWake)) modeAt = minOf(previousWake, night.bedAt)
    return night.copy(modeAt = modeAt)
}

private fun BedtimeConfig.bedAndWake(evening: LocalDate, zone: ZoneId): NightWindow {
    val times = timesFor(evening)
    val bedDate = if (times.bed >= NOON) evening else evening.plusDays(1)
    val bedAt = ZonedDateTime.of(bedDate, times.bed, zone).withEarlierOffsetAtOverlap()
    var wakeAt = ZonedDateTime.of(bedDate, times.wake, zone).withEarlierOffsetAtOverlap()
    if (!wakeAt.isAfter(bedAt)) {
        wakeAt = ZonedDateTime.of(bedDate.plusDays(1), times.wake, zone).withEarlierOffsetAtOverlap()
    }
    return NightWindow(evening, bedAt, wakeAt)
}

/** The lead only matters while the mode is on; a corrupt stored value is clamped. */
private fun BedtimeConfig.effectiveModeLead(): Int = if (dnd) modeLeadMinutes.coerceIn(0, MAX_MODE_LEAD) else 0

/** Stores a new lead; a running mode stays on even if the new lead would start it later (see [keepModeRunning]). */
fun BedtimeConfig.withModeLead(minutes: Int, now: ZonedDateTime): BedtimeConfig =
    keepModeRunning(copy(modeLeadMinutes = minutes), now)

/**
 * [changed] is this config after a settings change. If the mode runs now and would stop only because the schedule
 * moved (lead shortened, bed time moved later), it stays on until that night's wake, as after "Start now": the mode
 * is never switched off and on again within one night. Explicit off switches still end it: bedtime or its mode off,
 * the night's bed switch off, a pause covering the night, skip, end by hand, or a wake time that has passed.
 */
fun BedtimeConfig.keepModeRunning(changed: BedtimeConfig, now: ZonedDateTime): BedtimeConfig {
    val running = activeNight(now) ?: return changed
    if (changed.activeNight(now) != null) return changed
    val evening = running.evening
    val switchedOff = !changed.enabled || !changed.dnd || !setting(changed, evening).bedOn ||
        changed.isPaused(evening) || changed.skipped == evening || changed.endedByHand == evening
    if (switchedOff || !now.isBefore(changed.window(evening, now.zone).wakeAt)) return changed
    val kept = changed.copy(startedEarlyAt = now)
    // "Start now" belongs to eveningForStartNow; keep it only if that is the running night.
    return if (kept.activeNight(now)?.evening == evening) kept else changed
}

/** At the start of the mode an earlier reminder is stale only if the mode starts at bed time; else it runs to bed. */
fun BedtimeConfig.reminderStaleAtStart(now: ZonedDateTime): Boolean =
    activeNight(now)?.let { it.modeAt == it.bedAt } ?: true

fun BedtimeConfig.isPaused(evening: LocalDate): Boolean {
    val until = pauseUntil ?: return false
    return evening.plusDays(1).isBefore(until)
}

/** Evenings worth scanning: 10 days from yesterday, moved forward to the end of a long pause. */
private fun BedtimeConfig.candidateEvenings(now: ZonedDateTime): List<LocalDate> {
    var first = now.toLocalDate().minusDays(1)
    pauseUntil?.minusDays(2)?.let { if (it.isAfter(first)) first = it }
    return (0L..9L).map { first.plusDays(it) }
}

fun BedtimeConfig.nextWake(now: ZonedDateTime): ZonedDateTime? {
    if (!enabled) return null
    val evenings = candidateEvenings(now)
    // Days off can cover all of these evenings: go on until the same number of evenings after the last day off.
    val end = wakeDaysOff.lastDay?.plusDays(evenings.size.toLong())
    val further = generateSequence(evenings.last().plusDays(1)) { it.plusDays(1) }
        .takeWhile { end != null && it <= end }
    return (evenings.asSequence() + further)
        .filter { setting(this, it).alarmOn && !isPaused(it) }
        .map { window(it, now.zone).wakeAt }
        .filter { it.isAfter(now) && it.toLocalDate() !in wakeDaysOff }
        .minOrNull()
}

fun BedtimeConfig.eveningForStartNow(now: ZonedDateTime): LocalDate {
    val yesterday = now.toLocalDate().minusDays(1)
    return if (now.isBefore(window(yesterday, now.zone).wakeAt)) yesterday else now.toLocalDate()
}

/** The night the mode should be on for at [now], or null. */
fun BedtimeConfig.activeNight(now: ZonedDateTime): NightWindow? {
    if (!enabled || !dnd) return null
    val today = now.toLocalDate()
    for (offset in -1L..1L) {
        val evening = today.plusDays(offset)
        if (!setting(this, evening).bedOn || isPaused(evening)) continue
        if (skipped == evening || endedByHand == evening) continue
        val w = window(evening, now.zone)
        if (!now.isBefore(w.modeAt) && now.isBefore(w.wakeAt)) return w
    }
    val early = startedEarlyAt ?: return null
    val evening = eveningForStartNow(early)
    if (endedByHand == evening) return null
    val w = window(evening, now.zone)
    return if (!now.isBefore(early) && now.isBefore(w.wakeAt)) w else null
}

fun BedtimeConfig.nextEvents(now: ZonedDateTime): BedtimeEvents {
    if (!enabled) return BedtimeEvents(null, null, null, null)
    val startedEvening = startedEarlyAt?.let { eveningForStartNow(it) }
    val nights = candidateEvenings(now)
        .filter {
            setting(this, it).bedOn && !isPaused(it) &&
                skipped != it && startedEvening != it && endedByHand != it
        }
        .map { window(it, now.zone) }

    fun earliest(times: List<ZonedDateTime>): ZonedDateTime? = times.filter { it.isAfter(now) }.minOrNull()
    fun reminder(minutes: Int?): ZonedDateTime? =
        minutes?.let { m -> earliest(nights.map { it.bedAt.minusMinutes(m.toLong()) }) }

    val start = earliest(nights.map { it.modeAt })
    val end = activeNight(now)?.wakeAt ?: nights.firstOrNull { it.modeAt == start }?.wakeAt
    var reminder1 = reminder(reminder1Minutes)
    var reminder2 = reminder(reminder2Minutes)
    // A reminder due exactly at the start of the mode is shown by the start itself, first and before the mode
    // silences it; two separate alarms at the same instant would race.
    val lead = effectiveModeLead()
    var startReminder: Int? = null
    if (lead > 0 && start != null) {
        if (reminder2Minutes == lead && reminder2 == start) { reminder2 = null; startReminder = 2 }
        if (reminder1Minutes == lead && reminder1 == start) { reminder1 = null; startReminder = 1 }
    }
    return BedtimeEvents(reminder1, reminder2, start, end, startReminder)
}

fun needsChargingHint(levelPercent: Int, charging: Boolean): Boolean =
    !charging && levelPercent < 30

/** A reminder that fires more than 5 minutes late is dropped. */
fun shouldShowReminder(plannedMillis: Long, nowMillis: Long): Boolean =
    nowMillis - plannedMillis <= LATE_REMINDER_LIMIT_MILLIS

enum class TileState { ACTIVE, INACTIVE, UNAVAILABLE }

/** State of the Quick Settings tile: unavailable when off, without the mode, or when tonight is paused. */
fun BedtimeConfig.tileState(now: ZonedDateTime): TileState = when {
    !enabled || !dnd || isPaused(eveningForStartNow(now)) -> TileState.UNAVAILABLE
    activeNight(now) != null -> TileState.ACTIVE
    else -> TileState.INACTIVE
}
