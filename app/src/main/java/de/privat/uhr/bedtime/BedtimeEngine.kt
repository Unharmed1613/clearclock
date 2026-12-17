package de.privat.uhr.bedtime

import android.util.Log
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.activeNight
import de.privat.uhr.core.bedtime.eveningForStartNow
import de.privat.uhr.core.bedtime.keepModeRunning
import de.privat.uhr.core.bedtime.nextEvents
import de.privat.uhr.core.bedtime.window
import de.privat.uhr.core.bedtime.withModeLead
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Brings the outside world in line with the bedtime config: the Do Not Disturb mode, the pending
 * reminder/start/end events and the bedtime wake-up alarm row. Every change to the config goes through here.
 *
 * Safe to call at any time and as often as needed (boot, time change, app start, every event).
 */
class BedtimeEngine(
    private val repo: BedtimeRepository,
    private val alarms: AlarmRepository,
    private val dnd: BedtimeDnd,
    private val events: BedtimeEventScheduler,
    /** Called after every sync, for the Quick Settings tile. */
    private val onSynced: () -> Unit = {},
    private val clock: () -> ZonedDateTime,
) {
    /** One sync at a time: boot, app start and receivers may all call in at once. */
    private val lock = Mutex()

    suspend fun sync() = lock.withLock { syncLocked() }

    /** Stores the changed config, then syncs. A running mode is not ended by a mere schedule move (keepModeRunning). */
    suspend fun change(block: (BedtimeConfig) -> BedtimeConfig) = lock.withLock {
        val now = clock()
        repo.update { it.keepModeRunning(block(it), now) }
        syncLocked()
    }

    /** Mode on now until the wake time of [eveningForStartNow]'s night; that night's later reminders are dropped. */
    suspend fun startNow() = lock.withLock {
        val now = clock()
        val config = repo.load()
        if (!config.enabled || config.activeNight(now) != null) return@withLock syncLocked()
        val evening = config.eveningForStartNow(now)
        repo.update {
            it.copy(
                startedEarlyAt = now,
                // An explicit start wins over an earlier skip or end of the same night.
                skipped = it.skipped.takeIf { d -> d != evening },
                endedByHand = it.endedByHand.takeIf { d -> d != evening },
            )
        }
        syncLocked()
    }

    /** Stores when the mode starts; a running mode stays on even if the new lead would start it later. */
    suspend fun setModeLead(minutes: Int) = lock.withLock {
        val now = clock()
        repo.update { it.withModeLead(minutes, now) }
        syncLocked()
    }

    /** Drops the running or coming night: its later reminders and its mode. The wake-up alarm stays. */
    suspend fun skipTonight() = lock.withLock {
        val now = clock()
        val config = repo.load()
        val evening = config.activeNight(now)?.evening ?: config.eveningForStartNow(now)
        repo.update {
            it.copy(
                skipped = evening,
                startedEarlyAt = it.startedEarlyAt.takeIf { s -> s == null || it.eveningForStartNow(s) != evening },
            )
        }
        syncLocked()
    }

    /** Ends the running night (tile, tab). The wake-up alarm stays. */
    suspend fun endTonight() = lock.withLock { endRunningNight() }

    /** The user switched the mode off in the system (status bar, settings): keep it off until wake. */
    suspend fun onEndedByUser() = lock.withLock { endRunningNight() }

    private suspend fun endRunningNight() {
        val now = clock()
        // Outside a night there is nothing to end, e.g. the system reporting our own switch-off at wake time.
        val night = repo.load().activeNight(now)
        if (night != null) repo.update { it.copy(endedByHand = night.evening) }
        syncLocked()
    }

    /**
     * Each step runs on its own: an error in one (a failing system call, a full rule list) is logged and never
     * escapes to the caller (boot, app start, receivers), and never stops the steps after it.
     */
    private suspend fun syncLocked() {
        val now = clock()
        val loaded = try {
            repo.load()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "bedtime sync: loading the config failed", e)
            return
        }
        var config = loaded
        step("clearing finished nights") { config = clearFinishedNights(loaded, now) }

        // The wake-up alarm first: it matters most and must not depend on the mode calls below.
        step("bedtime alarm") { if (config.enabled) alarms.ensureBedtimeAlarm() else alarms.removeBedtimeAlarm() }

        step("events") {
            val next = config.nextEvents(now)
            events.set(BedtimeEvent.REMINDER_1, next.reminder1)
            events.set(BedtimeEvent.REMINDER_2, next.reminder2)
            events.setStart(next.start, next.startReminder)
            events.set(BedtimeEvent.END, next.end)
        }

        step("mode") {
            if (!config.enabled || !config.dnd) {
                dnd.remove()
            } else {
                val active = config.activeNight(now) != null && dnd.hasAccess()
                dnd.setActive(active, config.effects)
            }
        }
        step("tile") { onSynced() }
    }

    private inline fun step(name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "bedtime sync: $name failed", e)
        }
    }

    private companion object {
        const val TAG = "BedtimeEngine"
    }

    /** Skip, early start and hand end belong to one night; forget them once its wake time has passed. */
    private suspend fun clearFinishedNights(config: BedtimeConfig, now: ZonedDateTime): BedtimeConfig {
        fun BedtimeConfig.over(evening: LocalDate) = !now.isBefore(window(evening, now.zone).wakeAt)
        fun BedtimeConfig.cleared() = copy(
            skipped = skipped?.takeUnless { over(it) },
            endedByHand = endedByHand?.takeUnless { over(it) },
            startedEarlyAt = startedEarlyAt?.takeUnless { over(eveningForStartNow(it)) },
        )
        if (config.cleared() == config) return config
        return repo.update { it.cleared() }
    }
}
