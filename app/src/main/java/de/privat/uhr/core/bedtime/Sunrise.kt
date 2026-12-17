package de.privat.uhr.core.bedtime

import java.time.Duration
import java.time.ZonedDateTime

/** A sunrise that would start this close to the wake time (or closer) is not caught up. */
private val MIN_CATCH_UP: Duration = Duration.ofMinutes(2)

/**
 * The wake time the running or coming sunrise belongs to: the next bedtime wake-up, if the sunrise is on and the
 * bedtime alarm is [alarmReady] (its switch on and no snooze running).
 */
fun BedtimeConfig.sunriseWake(alarmReady: Boolean, now: ZonedDateTime): ZonedDateTime? {
    if (!enabled || !sunrise || !alarmReady) return null
    return nextWake(now)
}

/**
 * When the next sunrise starts: [sunriseMinutes] before the next wake. Inside that window (boot, late sync) it starts
 * at [now] if at least 2 minutes are left. A wake whose sunrise was already handled never gets a second one; then, as
 * when it is too late, the following morning's start is returned.
 */
fun BedtimeConfig.sunriseStart(alarmReady: Boolean, now: ZonedDateTime): ZonedDateTime? {
    val wake = sunriseWake(alarmReady, now) ?: return null
    val handled = sunriseHandledWake?.toInstant() == wake.toInstant()
    val start = startFor(wake)
    return when {
        !handled && start.isAfter(now) -> start
        !handled && Duration.between(now, wake) >= MIN_CATCH_UP -> now
        // This morning's sunrise is done or too late: plan the following morning's.
        else -> nextWake(wake)?.let(::startFor)
    }
}

/** Real minutes: across a DST change the sunrise still lasts its length. */
private fun BedtimeConfig.startFor(wake: ZonedDateTime): ZonedDateTime =
    ZonedDateTime.ofInstant(wake.toInstant().minus(Duration.ofMinutes(sunriseMinutes.toLong())), wake.zone)

/**
 * The display effects the mode should carry at [now]: none during the sunrise of a running night, so its colours are
 * not turned grey; Do Not Disturb itself stays. Time-based only, so a skipped sunrise ends them as well.
 */
fun BedtimeConfig.effectsNow(alarmReady: Boolean, now: ZonedDateTime): DisplayEffects {
    val night = activeNight(now) ?: return effects
    val wake = sunriseWake(alarmReady, now) ?: return effects
    if (wake.toInstant() != night.wakeAt.toInstant()) return effects
    val start = wake.toInstant().minus(Duration.ofMinutes(sunriseMinutes.toLong()))
    return if (now.toInstant().isBefore(start)) effects else DisplayEffects()
}

/** How far the sunrise is, 0 at [startMillis] to 1 at [wakeMillis], clamped. */
fun sunriseProgress(startMillis: Long, wakeMillis: Long, nowMillis: Long): Float {
    if (wakeMillis <= startMillis) return 1f
    return ((nowMillis - startMillis).toFloat() / (wakeMillis - startMillis)).coerceIn(0f, 1f)
}
