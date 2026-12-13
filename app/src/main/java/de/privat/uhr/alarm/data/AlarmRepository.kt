package de.privat.uhr.alarm.data

import de.privat.uhr.alarm.schedule.AlarmScheduler
import de.privat.uhr.core.alarm.nextTrigger
import kotlinx.coroutines.flow.Flow
import java.time.ZonedDateTime

/** Einzige Stelle, die Wecker speichert UND beim AlarmManager plant – beides bleibt so konsistent. */
class AlarmRepository(
    private val dao: AlarmDao,
    private val scheduler: AlarmScheduler,
    private val clock: () -> ZonedDateTime,
) {
    val alarms: Flow<List<AlarmEntity>> get() = dao.observeAll()

    suspend fun get(id: Long): AlarmEntity? = dao.get(id)
    suspend fun getAll(): List<AlarmEntity> = dao.getAll()

    /** Nächster Zeitpunkt (epoch ms): laufendes Schlummern hat Vorrang. */
    fun triggerFor(a: AlarmEntity, now: ZonedDateTime = clock()): Long =
        a.snoozedUntil?.takeIf { it > now.toInstant().toEpochMilli() }
            ?: nextTrigger(a.hour, a.minute, a.weekdays, now).toInstant().toEpochMilli()

    suspend fun upsert(alarm: AlarmEntity): Long {
        // Room-@Upsert liefert bei Update einer bestehenden Zeile -1, nicht die ID.
        val inserted = dao.upsert(alarm)
        val id = if (alarm.id != 0L) alarm.id else inserted
        apply(dao.get(id) ?: return id)
        return id
    }

    suspend fun delete(id: Long) {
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
        apply(a.copy(enabled = !a.weekdays.isEmpty, snoozedUntil = null))
    }

    /** Speichert [a] und plant bzw. storniert passend. */
    internal suspend fun apply(a: AlarmEntity) {
        if (a.enabled) {
            val at = triggerFor(a)
            dao.upsert(a.copy(lastScheduledAt = at))
            scheduler.schedule(a.id, at)
        } else {
            dao.upsert(a.copy(lastScheduledAt = null))
            scheduler.cancel(a.id)
        }
    }

    fun now(): ZonedDateTime = clock()
}
