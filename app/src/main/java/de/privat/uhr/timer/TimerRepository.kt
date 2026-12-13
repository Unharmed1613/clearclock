package de.privat.uhr.timer

import de.privat.uhr.core.timer.TimerState
import de.privat.uhr.core.timer.startTimer
import de.privat.uhr.timer.data.TimerDao
import de.privat.uhr.timer.data.TimerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Seiteneffekte eines Timer-Wechsels – in Tests ersetzbar. */
interface TimerEffects {
    fun schedule(id: Long, atMillis: Long)
    fun cancel(id: Long)
    /** Alle Timer-Benachrichtigungen auf diesen Stand bringen (fehlende entfernen). */
    fun show(all: List<TimerEntity>, now: Long)
    /** Dieser Timer klingelt (nicht mehr) – Klingeln für ihn beenden, falls es läuft. */
    fun stoppedRinging(id: Long)
}

/** Mehrere Timer in Room; jeder wird einzeln im AlarmManager geplant und hat eine eigene Benachrichtigung. */
class TimerRepository(
    private val dao: TimerDao,
    private val fx: TimerEffects,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    val timers: Flow<List<TimerEntity>> = dao.observeAll()

    suspend fun get(id: Long): TimerEntity? = dao.get(id)
    suspend fun all(): List<TimerEntity> = dao.getAll()

    /** Abgelaufene, noch laufende Timer (= die gerade klingeln sollen). */
    suspend fun ringing(): List<TimerEntity> = clock().let { now -> dao.getAll().filter { it.state.isRinging(now) } }

    suspend fun add(ms: Long, label: String): Long = mutex.withLock {
        val now = clock()
        val t = TimerEntity(label = label.trim(), durationMillis = 0, totalMillis = 0, endAtEpochMillis = null,
            pausedRemainingMillis = null, createdAt = now).with(startTimer(ms, now))
        val id = dao.insert(t)
        sync(t.copy(id = id), now)
        id
    }

    suspend fun pause(id: Long) = change(id) { s, now -> s.pause(now) }
    suspend fun resume(id: Long) = change(id) { s, now -> s.resume(now) }
    suspend fun plusMinute(id: Long) = change(id) { s, now -> s.plusMinute(now) }
    suspend fun reset(id: Long) = change(id) { s, _ -> s.reset() }

    suspend fun rename(id: Long, label: String) = mutex.withLock {
        val t = dao.get(id) ?: return@withLock
        val renamed = t.copy(label = label.trim())
        dao.update(renamed)
        sync(renamed, clock())
    }

    suspend fun delete(id: Long) = mutex.withLock {
        dao.delete(id)
        fx.cancel(id)
        fx.stoppedRinging(id)
        fx.show(dao.getAll(), clock())
    }

    /**
     * Nach Neustart/App-Update und beim Öffnen der App: alle Alarme und Benachrichtigungen wiederherstellen.
     * An expired timer is not cancelled: its alarm may be on its way at this very moment.
     */
    suspend fun resync() = mutex.withLock {
        val now = clock()
        dao.getAll().filterNot { it.state.isRinging(now) }.forEach { schedule(it, now) }
        fx.show(dao.getAll(), now)
    }

    /** Einmalige Übernahme des früheren Einzel-Timers. */
    suspend fun importLegacy(s: TimerState) = mutex.withLock {
        val now = clock()
        val t = TimerEntity(durationMillis = 0, totalMillis = 0, endAtEpochMillis = null, pausedRemainingMillis = null, createdAt = now).with(s)
        sync(t.copy(id = dao.insert(t)), now)
    }

    private suspend fun change(id: Long, f: (TimerState, Long) -> TimerState) = mutex.withLock {
        val now = clock()
        val t = dao.get(id) ?: return@withLock
        val changed = t.with(f(t.state, now))
        dao.update(changed)
        sync(changed, now)
    }

    private suspend fun sync(t: TimerEntity, now: Long) {
        schedule(t, now)
        if (!t.state.isRinging(now)) fx.stoppedRinging(t.id)
        fx.show(dao.getAll(), now)
    }

    private fun schedule(t: TimerEntity, now: Long) {
        val end = t.endAtEpochMillis
        if (end != null && end > now) fx.schedule(t.id, end) else fx.cancel(t.id)
    }
}
