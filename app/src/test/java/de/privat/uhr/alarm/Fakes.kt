package de.privat.uhr.alarm

import de.privat.uhr.alarm.data.AlarmDao
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.schedule.AlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDao : AlarmDao {
    val rows = MutableStateFlow<Map<Long, AlarmEntity>>(emptyMap())
    private var nextId = 1L
    override fun observeAll(): Flow<List<AlarmEntity>> = error("unused")
    override suspend fun getAll() = rows.value.values.toList()
    override suspend fun get(id: Long) = rows.value[id]
    /** Wie Room-@Upsert: Insert liefert die Row-ID, ein Update einer bestehenden Zeile -1. */
    override suspend fun upsert(alarm: AlarmEntity): Long {
        val exists = alarm.id != 0L && alarm.id in rows.value
        val id = if (alarm.id == 0L) nextId++ else alarm.id
        rows.value = rows.value + (id to alarm.copy(id = id))
        return if (exists) -1 else id
    }
    override suspend fun delete(id: Long) { rows.value = rows.value - id }
}

class FakeScheduler : AlarmScheduler {
    val scheduled = mutableMapOf<Long, Long>()
    override fun schedule(alarmId: Long, triggerAtMillis: Long) { scheduled[alarmId] = triggerAtMillis }
    override fun cancel(alarmId: Long) { scheduled.remove(alarmId) }
}
