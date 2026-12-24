package de.privat.uhr.alarm.data

import de.privat.uhr.core.alarm.DaysOff
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Stores the days off. Every change is followed by [onChanged], which moves the alarms. */
class DaysOffRepository(
    private val dao: DaysOffDao,
    private val onChanged: suspend () -> Unit,
    private val today: () -> LocalDate,
) {
    /** Sorted by first day; may still hold entries that ended in the last days (see [prune]). */
    val entries: Flow<List<DaysOffEntity>> get() = dao.observeAll()

    /** One change at a time, so the alarms always end up with the latest days off. */
    private val lock = Mutex()

    suspend fun load(): DaysOff = DaysOff(dao.getAll().map { it.span })

    suspend fun save(entry: DaysOffEntity) = change { dao.upsert(entry) }

    suspend fun delete(id: Long) = change { dao.delete(id) }

    /** Not cancellable: closing the app between the two steps would leave alarms silent on days that are not off. */
    private suspend fun change(write: suspend () -> Unit) = withContext(NonCancellable) {
        lock.withLock {
            write()
            onChanged()
        }
    }

    /** Forgets ended entries. Two days late, because flying west can turn the date back. No alarm depends on them. */
    suspend fun prune() = dao.deleteEndedBefore(today().minusDays(2).toEpochDay())
}
