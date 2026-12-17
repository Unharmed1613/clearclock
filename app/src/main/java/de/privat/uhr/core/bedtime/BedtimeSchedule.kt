package de.privat.uhr.core.bedtime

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
)

data class NightWindow(val evening: LocalDate, val bedAt: ZonedDateTime, val wakeAt: ZonedDateTime)

data class BedtimeEvents(
    val reminder1: ZonedDateTime?,
    val reminder2: ZonedDateTime?,
    val start: ZonedDateTime?,
    val end: ZonedDateTime?,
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
    val times = timesFor(evening)
    val bedDate = if (times.bed >= NOON) evening else evening.plusDays(1)
    val bedAt = ZonedDateTime.of(bedDate, times.bed, zone).withEarlierOffsetAtOverlap()
    var wakeAt = ZonedDateTime.of(bedDate, times.wake, zone).withEarlierOffsetAtOverlap()
    if (!wakeAt.isAfter(bedAt)) {
        wakeAt = ZonedDateTime.of(bedDate.plusDays(1), times.wake, zone).withEarlierOffsetAtOverlap()
    }
    return NightWindow(evening, bedAt, wakeAt)
}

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
    return candidateEvenings(now)
        .filter { setting(this, it).alarmOn && !isPaused(it) }
        .map { window(it, now.zone).wakeAt }
        .filter { it.isAfter(now) }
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
        if (!now.isBefore(w.bedAt) && now.isBefore(w.wakeAt)) return w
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

    val start = earliest(nights.map { it.bedAt })
    val end = activeNight(now)?.wakeAt ?: nights.firstOrNull { it.bedAt == start }?.wakeAt
    return BedtimeEvents(reminder(reminder1Minutes), reminder(reminder2Minutes), start, end)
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
