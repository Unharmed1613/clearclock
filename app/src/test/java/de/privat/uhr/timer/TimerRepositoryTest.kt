package de.privat.uhr.timer

import de.privat.uhr.core.timer.TimerState
import de.privat.uhr.core.timer.startTimer
import de.privat.uhr.timer.data.TimerDao
import de.privat.uhr.timer.data.TimerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeTimerDao : TimerDao {
    val rows = MutableStateFlow<Map<Long, TimerEntity>>(emptyMap())
    private var nextId = 1L
    override fun observeAll(): Flow<List<TimerEntity>> = rows.map { it.values.sortedBy(TimerEntity::createdAt) }
    override suspend fun getAll() = rows.value.values.sortedBy(TimerEntity::createdAt)
    override suspend fun get(id: Long) = rows.value[id]
    override suspend fun insert(timer: TimerEntity): Long {
        val id = nextId++
        rows.value = rows.value + (id to timer.copy(id = id))
        return id
    }
    override suspend fun update(timer: TimerEntity) { rows.value = rows.value + (timer.id to timer) }
    override suspend fun delete(id: Long) { rows.value = rows.value - id }
}

class FakeEffects : TimerEffects {
    val scheduled = mutableMapOf<Long, Long>()
    val shown = mutableMapOf<Long, TimerEntity>()
    val notRinging = mutableListOf<Long>()
    override fun schedule(id: Long, atMillis: Long) { scheduled[id] = atMillis }
    override fun cancel(id: Long) { scheduled.remove(id) }
    override fun show(all: List<TimerEntity>, now: Long) { shown.clear(); all.forEach { shown[it.id] = it } }
    override fun stoppedRinging(id: Long) { notRinging += id }
}

class TimerRepositoryTest {
    private var now = 1_000_000L
    private val dao = FakeTimerDao()
    private val fx = FakeEffects()
    private val repo = TimerRepository(dao, fx) { now }

    @Test fun twoTimersRunIndependently() = runTest {
        val a = repo.add(60_000, "Pizza")
        val b = repo.add(300_000, "")
        assertEquals(now + 60_000, fx.scheduled[a])
        assertEquals(now + 300_000, fx.scheduled[b])
        assertEquals(setOf(a, b), fx.shown.keys)
        assertEquals("Pizza", dao.get(a)!!.label)
    }

    @Test fun pausingOneLeavesTheOtherScheduled() = runTest {
        val a = repo.add(60_000, "")
        val b = repo.add(300_000, "")
        now += 10_000
        repo.pause(a)
        assertNull(fx.scheduled[a])
        assertEquals(now - 10_000 + 300_000, fx.scheduled[b])
        assertEquals(50_000L, dao.get(a)!!.pausedRemainingMillis)
    }

    @Test fun resumeReschedulesFromNow() = runTest {
        val a = repo.add(60_000, "")
        now += 10_000; repo.pause(a)
        now += 100_000; repo.resume(a)
        assertEquals(now + 50_000, fx.scheduled[a])
    }

    @Test fun deleteCancelsAndHidesOnlyThatTimer() = runTest {
        val a = repo.add(60_000, "")
        val b = repo.add(60_000, "")
        repo.delete(a)
        assertNull(dao.get(a))
        assertFalse(a in fx.scheduled)
        assertEquals(setOf(b), fx.shown.keys)
        assertTrue(a in fx.notRinging)
    }

    @Test fun plusMinuteOnRingingTimerRestartsOneMinuteAndStopsItsRinging() = runTest {
        val a = repo.add(60_000, "")
        now += 70_000
        repo.plusMinute(a)
        assertEquals(now + 60_000, fx.scheduled[a])
        assertTrue(a in fx.notRinging)
    }

    @Test fun renameKeepsSchedule() = runTest {
        val a = repo.add(60_000, "")
        repo.rename(a, "  Eier  ")
        assertEquals("Eier", dao.get(a)!!.label)
        assertEquals(now + 60_000, fx.scheduled[a])
    }

    @Test fun ringingReturnsOnlyExpiredRunningTimers() = runTest {
        val a = repo.add(60_000, "")
        val b = repo.add(300_000, "")
        now += 61_000
        assertEquals(listOf(a), repo.ringing().map { it.id })
        repo.pause(b)
        assertEquals(listOf(a), repo.ringing().map { it.id })
    }

    @Test fun legacySingleTimerIsTakenOver() = runTest {
        val legacy: TimerState = startTimer(600_000, now - 100_000)
        repo.importLegacy(legacy)
        val all = dao.getAll()
        assertEquals(1, all.size)
        assertEquals(now + 500_000, fx.scheduled[all[0].id])
    }

    @Test fun resyncSchedulesRunningTimersAgain() = runTest {
        val running = repo.add(300_000, "Pizza")
        val paused = repo.add(60_000, "")
        repo.pause(paused)
        fx.scheduled.clear(); fx.shown.clear()
        now += 10_000
        repo.resync()
        assertEquals(mapOf(running to now - 10_000 + 300_000), fx.scheduled)
        assertEquals(setOf(running, paused), fx.shown.keys)
    }

    @Test fun resyncDoesNotCancelATimerThatEndsRightNow() = runTest {
        val a = repo.add(60_000, "")
        now += 60_000
        repo.resync()
        assertTrue(a in fx.scheduled)
    }
}
