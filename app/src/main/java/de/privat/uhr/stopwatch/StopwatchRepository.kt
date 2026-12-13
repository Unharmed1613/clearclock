package de.privat.uhr.stopwatch

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import de.privat.uhr.common.prefs
import de.privat.uhr.core.stopwatch.StopwatchState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Stoppuhr-Zustand in DataStore (überlebt Prozess-Ende) + Benachrichtigung. */
class StopwatchRepository(private val context: Context) {
    private val mutex = Mutex()
    val state: Flow<StopwatchState> = context.prefs.data.map { it.toStopwatch() }

    suspend fun start() = update { it.start(now()) }
    suspend fun pause() = update { it.pause(now()) }
    suspend fun lap() = update { it.lap(now()) }
    suspend fun reset() = update { it.reset() }

    /** Resets after a real reboot; otherwise (app update, force stop) only refreshes the notification. */
    suspend fun onBoot(bootBroadcast: Boolean) = updateWithBootCount { state, savedBootCount ->
        if (bootBroadcast) state.afterBootBroadcast(savedBootCount, bootCount()) else state
    }

    /** The app came to the front: brings back a lost notification and drops a state from another boot or phone. */
    suspend fun onAppOpened() = updateWithBootCount { state, savedBootCount -> state.afterAppOpened(savedBootCount, bootCount()) }

    private suspend fun update(f: (StopwatchState) -> StopwatchState) = updateWithBootCount { state, _ -> f(state) }

    private suspend fun updateWithBootCount(f: (StopwatchState, Int?) -> StopwatchState) = mutex.withLock {
        val before = context.prefs.data.first()
        val after = f(before.toStopwatch(), before[BOOT_COUNT])
        val bootCount = bootCount()
        context.prefs.edit { p ->
            if (after.startedAtElapsed != null) p[STARTED] = after.startedAtElapsed else p.remove(STARTED)
            p[ACCUMULATED] = after.accumulatedMillis
            p[LAPS] = after.laps.joinToString(",")
            if (bootCount != null) p[BOOT_COUNT] = bootCount else p.remove(BOOT_COUNT)
        }
        StopwatchNotification.update(context, after, now())
    }

    private fun now() = SystemClock.elapsedRealtime()

    private fun bootCount(): Int? =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1).takeIf { it >= 0 }

    private companion object {
        val STARTED = longPreferencesKey("sw_started")
        val ACCUMULATED = longPreferencesKey("sw_accumulated")
        val LAPS = stringPreferencesKey("sw_laps")
        val BOOT_COUNT = intPreferencesKey("sw_boot_count")

        fun Preferences.toStopwatch() = StopwatchState(
            startedAtElapsed = this[STARTED],
            accumulatedMillis = this[ACCUMULATED] ?: 0L,
            laps = this[LAPS]?.split(',')?.mapNotNull { it.toLongOrNull() } ?: emptyList(),
        )
    }
}
