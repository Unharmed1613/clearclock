package de.privat.uhr.alarm

import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.schedule.RescheduleAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmRepositoryTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private var now = ZonedDateTime.of(2026, 12, 7, 8, 0, 0, 0, zone)
    private val dao = FakeDao()
    private val scheduler = FakeScheduler()
    private val repo = AlarmRepository(dao, scheduler) { now }
    private fun at(h: Int, m: Int) = ZonedDateTime.of(2026, 12, 7, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun enabledAlarmIsScheduled() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        assertEquals(at(9, 0), scheduler.scheduled[id])
        assertEquals(at(9, 0), dao.get(id)!!.lastScheduledAt)
    }

    @Test fun editingExistingAlarmReschedulesAtNewTime() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        val edited = dao.get(id)!!.copy(hour = 10, minute = 30)
        assertEquals(id, repo.upsert(edited))
        assertEquals(at(10, 30), scheduler.scheduled[id])
    }

    @Test fun dismissingStaleSnoozeDoesNotReEnableSwitchedOffAlarm() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 8, minute = 0, days = 0b1111111))
        repo.snooze(id)
        repo.setEnabled(id, false)
        repo.dismissSnooze(id)
        assertFalse(dao.get(id)!!.enabled)
        assertNull(scheduler.scheduled[id])
    }

    @Test fun dismissingActiveSnoozeMovesToNextOccurrence() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 8, minute = 0, days = 0b1111111))
        repo.snooze(id)
        repo.dismissSnooze(id)
        assertNull(dao.get(id)!!.snoozedUntil)
        assertEquals(at(8, 0) + 86_400_000, scheduler.scheduled[id])
    }

    @Test fun disabledAlarmIsCancelled() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        repo.setEnabled(id, false)
        assertNull(scheduler.scheduled[id])
    }

    @Test fun snoozeUsesAlarmInterval() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 8, minute = 0, snoozeMinutes = 15))
        repo.snooze(id)
        assertEquals(at(8, 15), scheduler.scheduled[id])
    }

    @Test fun oneShotDisabledAfterRinging() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        now = now.withHour(9)
        repo.onRang(id)
        assertFalse(dao.get(id)!!.enabled)
        assertNull(scheduler.scheduled[id])
    }

    @Test fun repeatingRescheduledAfterRinging() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0, days = 0b1111111))
        now = now.withHour(9)
        repo.onRang(id)
        assertTrue(dao.get(id)!!.enabled)
        assertEquals(at(9, 0) + 86_400_000, scheduler.scheduled[id])
    }

    @Test fun rebootKeepsSnoozeTime() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 8, minute = 0, snoozeMinutes = 10))
        repo.snooze(id)
        scheduler.scheduled.clear()
        RescheduleAll(repo, onRingNow = {}, onMissed = {})()
        assertEquals(at(8, 10), scheduler.scheduled[id])
    }

    @Test fun rebootRecentMissRingsNow() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        now = now.withHour(9).withMinute(10)
        val rung = mutableListOf<Long>()
        RescheduleAll(repo, onRingNow = { rung += it }, onMissed = {})()
        assertEquals(listOf(id), rung)
    }

    @Test fun rebootOldMissNotifiesAndDisablesOneShot() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        now = now.withHour(11)
        val missed = mutableListOf<Long>()
        RescheduleAll(repo, onRingNow = {}, onMissed = { missed += it.id })()
        assertEquals(listOf(id), missed)
        assertFalse(dao.get(id)!!.enabled)
    }
}
