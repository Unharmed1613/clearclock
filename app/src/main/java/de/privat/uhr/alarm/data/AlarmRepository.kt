package de.privat.uhr.alarm.data

import de.privat.uhr.alarm.schedule.AlarmScheduler
import de.privat.uhr.core.alarm.nextTrigger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZonedDateTime

/** Einzige Stelle, die Wecker speichert UND beim AlarmManager plant – beides bleibt so konsistent. */
class AlarmRepository(
    private val dao: AlarmDao,
    private val scheduler: AlarmScheduler,
    /** Next wake-up of the bedtime schedule after the given moment; null when no day is planned. */
    private val bedtimeWake: suspend (ZonedDateTime) -> ZonedDateTime? = { null },
    private val clock: () -> ZonedDateTime,
) {
    val alarms: Flow<List<AlarmEntity>> get() = dao.observeAll()

    suspend fun get(id: Long): AlarmEntity? = dao.get(id)
    suspend fun getAll(): List<AlarmEntity> = dao.getAll()

    /**
     * Nächster Zeitpunkt (epoch ms) für die Anzeige: laufendes Schlummern hat Vorrang.
     * A bedtime alarm reports what [apply] last scheduled (null when nothing is scheduled).
     */
    fun triggerFor(a: AlarmEntity, now: ZonedDateTime = clock()): Long? {
        a.snoozedUntil?.takeIf { it > now.toInstant().toEpochMilli() }?.let { return it }
        if (a.kind == AlarmEntity.KIND_BEDTIME) return a.lastScheduledAt
        return nextTrigger(a.hour, a.minute, a.weekdays, now).toInstant().toEpochMilli()
    }

    /** The instant [apply] schedules. Bedtime asks the schedule (which loads itself if needed). */
    private suspend fun schedulingTrigger(a: AlarmEntity, now: ZonedDateTime): Long? {
        a.snoozedUntil?.takeIf { it > now.toInstant().toEpochMilli() }?.let { return it }
        if (a.kind == AlarmEntity.KIND_BEDTIME) return bedtimeWake(now)?.toInstant()?.toEpochMilli()
        return nextTrigger(a.hour, a.minute, a.weekdays, now).toInstant().toEpochMilli()
    }

    suspend fun bedtimeAlarm(): AlarmEntity? = dao.getAll().firstOrNull { it.kind == AlarmEntity.KIND_BEDTIME }

    /** Serialises create and remove of the bedtime row, so concurrent syncs never leave two rows. */
    private val bedtimeLock = Mutex()

    /** Creates the bedtime alarm row if missing and applies it. Returns its id. */
    suspend fun ensureBedtimeAlarm(): Long = bedtimeLock.withLock {
        val existing = bedtimeAlarm()
        if (existing != null) {
            applyUnlessGoingOff(existing)
            return existing.id
        }
        upsert(AlarmEntity(hour = 0, minute = 0, label = "", enabled = true, kind = AlarmEntity.KIND_BEDTIME))
    }

    /** Re-applies the bedtime row after a schedule change; a running snooze stays. */
    suspend fun refreshBedtimeAlarm() = bedtimeLock.withLock {
        bedtimeAlarm()?.let { applyUnlessGoingOff(it) }
    }

    /**
     * Sound, vibration and snooze length of the bedtime row, edited in the bedtime tab. Only those three fields are
     * taken over: time, switch and schedule stay as they are, so an edit never moves or drops a coming ring.
     */
    suspend fun editBedtimeAlarm(block: (AlarmEntity) -> AlarmEntity) = bedtimeLock.withLock {
        val a = bedtimeAlarm() ?: return@withLock
        val edited = block(a)
        dao.upsert(a.copy(ringtoneUri = edited.ringtoneUri, vibrate = edited.vibrate, snoozeMinutes = edited.snoozeMinutes))
    }

    suspend fun removeBedtimeAlarm() = bedtimeLock.withLock {
        val a = bedtimeAlarm() ?: return@withLock
        scheduler.cancel(a.id)
        dao.delete(a.id)
    }

    /**
     * Leaves an enabled row alone while its scheduled time lies within [now − 30 min, now + 5 s], the missed-ring
     * window of decideMissed: it is ringing, about to ring, or RescheduleAll has just asked it to ring late, and
     * applying it now would move it to the next night and lose this ring (onRang moves it on afterwards).
     * Outside that window the row is applied normally, so a stale row heals on the next sync.
     */
    private suspend fun applyUnlessGoingOff(a: AlarmEntity) {
        val last = a.lastScheduledAt
        val nowMs = clock().toInstant().toEpochMilli()
        if (a.enabled && last != null && last - nowMs in -MISSED_RING_WINDOW_MS..ABOUT_TO_GO_OFF_MS) return
        apply(a)
    }

    suspend fun upsert(alarm: AlarmEntity): Long {
        // Room-@Upsert liefert bei Update einer bestehenden Zeile -1, nicht die ID.
        val inserted = dao.upsert(alarm)
        val id = if (alarm.id != 0L) alarm.id else inserted
        apply(dao.get(id) ?: return id)
        return id
    }

    suspend fun delete(id: Long) {
        if (dao.get(id)?.kind == AlarmEntity.KIND_BEDTIME) return
        scheduler.cancel(id)
        dao.delete(id)
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        val a = dao.get(id) ?: return
        apply(a.copy(enabled = enabled, snoozedUntil = null))
    }

    suspend fun snooze(id: Long) {
        val a = dao.get(id) ?: return
        val until = clock().plusMinutes(a.snoozeMinutes.toLong()).toInstant().toEpochMilli()
        apply(a.copy(enabled = true, snoozedUntil = until))
    }

    /** „Beenden“ aus der Schlummer-Benachrichtigung: nur wirksam, solange wirklich geschlummert wird. */
    suspend fun dismissSnooze(id: Long) {
        val a = dao.get(id) ?: return
        if (a.enabled && a.snoozedUntil != null) onRang(id)
    }

    /** Nach Klingeln/Beenden: einmalige Wecker aus, wiederholende auf nächstes Vorkommen. */
    suspend fun onRang(id: Long) {
        val a = dao.get(id) ?: return
        apply(a.copy(enabled = a.kind == AlarmEntity.KIND_BEDTIME || !a.weekdays.isEmpty, snoozedUntil = null))
    }

    /** Speichert [a] und plant bzw. storniert passend. */
    internal suspend fun apply(a: AlarmEntity) {
        val now = clock()
        val at = if (a.enabled) schedulingTrigger(a, now) else null
        // The bedtime row shows the wake time (not a snooze time) as its hour and minute.
        val row = if (a.kind == AlarmEntity.KIND_BEDTIME) {
            bedtimeWake(now)?.let { a.copy(hour = it.hour, minute = it.minute) } ?: a
        } else a
        dao.upsert(row.copy(lastScheduledAt = at))
        if (at != null) scheduler.schedule(a.id, at) else scheduler.cancel(a.id)
    }

    fun now(): ZonedDateTime = clock()

    private companion object {
        const val ABOUT_TO_GO_OFF_MS = 5_000L
        /** Same 30 minutes as decideMissed's grace period. */
        const val MISSED_RING_WINDOW_MS = 30 * 60_000L
    }
}
