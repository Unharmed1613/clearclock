package de.privat.uhr.alarm

import de.privat.uhr.alarm.data.AlarmDao
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.schedule.RescheduleAll
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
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

    /** Opening the app, for example after a restore from Google backup: the list is there, the system alarms are not. */
    private suspend fun openApp(rung: MutableList<Long> = mutableListOf(), missed: MutableList<Long> = mutableListOf()) =
        RescheduleAll(repo, onRingNow = { rung += it }, onMissed = { missed += it.id }, whileAppOpens = true)()

    @Test fun openingTheAppSchedulesRestoredAlarms() = runTest {
        val on = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        val off = repo.upsert(AlarmEntity(hour = 10, minute = 0))
        repo.setEnabled(off, false)
        scheduler.scheduled.clear()
        openApp()
        assertEquals(mapOf(on to at(9, 0)), scheduler.scheduled)
    }

    @Test fun openingTheAppMovesLongMissedRepeatingAlarmToNextDay() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0, days = 0b1111111))
        scheduler.scheduled.clear()
        now = now.withHour(12)
        val missed = mutableListOf<Long>()
        openApp(missed = missed)
        assertEquals(listOf(id), missed)
        assertEquals(at(9, 0) + 86_400_000, scheduler.scheduled[id])
    }

    @Test fun openingTheAppLeavesAnAlarmAloneThatGoesOffRightNow() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        val before = dao.get(id)
        val rung = mutableListOf<Long>()
        scheduler.scheduled.clear()
        for (moment in listOf(now.withHour(8).withMinute(59).withSecond(58), now.withHour(9), now.withHour(9).withSecond(30))) {
            now = moment
            openApp(rung = rung)
        }
        assertEquals(emptyList<Long>(), rung)
        assertEquals(emptyMap<Long, Long>(), scheduler.scheduled)
        assertEquals(before, dao.get(id))
    }

    @Test fun openingTheAppRingsForAnAlarmLostMinutesAgo() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0))
        now = now.withHour(9).withMinute(5)
        val rung = mutableListOf<Long>()
        openApp(rung = rung)
        assertEquals(listOf(id), rung)
    }

    // --- Bedtime wake-up alarm (kind = 1) ---

    private var wake: ZonedDateTime? = ZonedDateTime.of(2026, 12, 8, 7, 0, 0, 0, zone)
    private val bedtimeRepo = AlarmRepository(dao, scheduler, bedtimeWake = { wake }) { now }
    private fun wakeMs(z: ZonedDateTime) = z.toInstant().toEpochMilli()

    @Test fun bedtimeAlarmUsesScheduleTime() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        assertEquals(wakeMs(wake!!), scheduler.scheduled[id])
        assertEquals(7, dao.get(id)!!.hour)
        assertEquals(0, dao.get(id)!!.minute)
    }

    @Test fun bedtimeAlarmStaysOnAfterRinging() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        wake = ZonedDateTime.of(2026, 12, 9, 6, 30, 0, 0, zone)
        bedtimeRepo.onRang(id)
        assertTrue(dao.get(id)!!.enabled)
        assertEquals(wakeMs(wake!!), scheduler.scheduled[id])
    }

    @Test fun bedtimeAlarmWithoutNextWakeIsCancelled() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        wake = null
        bedtimeRepo.refreshBedtimeAlarm()
        assertFalse(id in scheduler.scheduled)
        assertTrue(dao.get(id)!!.enabled)
    }

    @Test fun refreshKeepsRunningSnooze() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        bedtimeRepo.snooze(id)
        val until = dao.get(id)!!.snoozedUntil!!
        wake = ZonedDateTime.of(2026, 12, 9, 6, 30, 0, 0, zone)
        bedtimeRepo.refreshBedtimeAlarm()
        assertEquals(until, scheduler.scheduled[id])
    }

    @Test fun bedtimeAlarmCannotBeDeleted() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        bedtimeRepo.delete(id)
        assertEquals(1, dao.get(id)!!.kind)
        assertEquals(wakeMs(wake!!), scheduler.scheduled[id])
    }

    @Test fun ensureBedtimeAlarmIsIdempotent() = runTest {
        val a = bedtimeRepo.ensureBedtimeAlarm()
        val b = bedtimeRepo.ensureBedtimeAlarm()
        assertEquals(a, b)
        assertEquals(1, dao.getAll().count { it.kind == AlarmEntity.KIND_BEDTIME })
    }

    @Test fun toggleFromCardIsSeenByBedtimeTab() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        bedtimeRepo.setEnabled(id, false)
        assertFalse(bedtimeRepo.bedtimeAlarm()!!.enabled)
        assertFalse(id in scheduler.scheduled)
    }

    @Test fun editingBedtimeSoundKeepsSchedule() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        val scheduledBefore = scheduler.scheduled[id]
        bedtimeRepo.editBedtimeAlarm { it.copy(ringtoneUri = "content://tone", vibrate = false, snoozeMinutes = 5) }
        val row = dao.get(id)!!
        assertEquals("content://tone", row.ringtoneUri)
        assertFalse(row.vibrate)
        assertEquals(5, row.snoozeMinutes)
        assertEquals(scheduledBefore, scheduler.scheduled[id])
        assertEquals(scheduledBefore, row.lastScheduledAt)
    }

    @Test fun editingBedtimeRowCannotChangeTimeKindOrSwitch() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        bedtimeRepo.editBedtimeAlarm { it.copy(hour = 3, minute = 3, kind = AlarmEntity.KIND_NORMAL, enabled = false, snoozeMinutes = 7) }
        val row = dao.get(id)!!
        assertEquals(7, row.hour)
        assertEquals(AlarmEntity.KIND_BEDTIME, row.kind)
        assertTrue(row.enabled)
        assertEquals(7, row.snoozeMinutes)
    }

    @Test fun editingWithoutBedtimeRowDoesNothing() = runTest {
        bedtimeRepo.editBedtimeAlarm { it.copy(vibrate = false) }
        assertTrue(dao.getAll().isEmpty())
    }

    @Test fun bedtimeAlarmSurvivesColdStart() = runTest {
        // Like Graph: the lambda loads the config on demand, so it works with a repository nobody has loaded yet.
        var loads = 0
        val cold = AlarmRepository(dao, scheduler, bedtimeWake = { loads++; wake }) { now }
        val id = cold.ensureBedtimeAlarm()
        wake = ZonedDateTime.of(2026, 12, 9, 6, 30, 0, 0, zone)
        cold.onRang(id)
        assertEquals(wakeMs(wake!!), scheduler.scheduled[id])
        assertTrue(dao.get(id)!!.enabled)
        assertTrue(loads >= 2)
    }

    @Test fun triggerForBedtimeReturnsWhatWasScheduled() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        assertEquals(wakeMs(wake!!), bedtimeRepo.triggerFor(dao.get(id)!!))
        bedtimeRepo.snooze(id)
        assertEquals(dao.get(id)!!.snoozedUntil, bedtimeRepo.triggerFor(dao.get(id)!!))
    }

    @Test fun concurrentEnsureCreatesOneBedtimeRow() = runTest {
        // A DAO that suspends between reading and writing, like Room does, so the two callers interleave.
        val yielding = object : AlarmDao by dao {
            override suspend fun getAll() = dao.getAll().also { yield() }
        }
        val r = AlarmRepository(yielding, scheduler, bedtimeWake = { wake }) { now }
        val a = async { r.ensureBedtimeAlarm() }
        val b = async { r.ensureBedtimeAlarm() }
        assertEquals(a.await(), b.await())
        assertEquals(1, dao.getAll().count { it.kind == AlarmEntity.KIND_BEDTIME })
    }

    @Test fun refreshLeavesABedtimeAlarmThatIsGoingOff() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        now = wake!!.plusSeconds(1)
        wake = ZonedDateTime.of(2026, 12, 9, 7, 0, 0, 0, zone)
        bedtimeRepo.refreshBedtimeAlarm()
        bedtimeRepo.ensureBedtimeAlarm()
        assertEquals(wakeMs(ZonedDateTime.of(2026, 12, 8, 7, 0, 0, 0, zone)), scheduler.scheduled[id])
        // The ring path still moves it on.
        bedtimeRepo.onRang(id)
        assertEquals(wakeMs(wake!!), scheduler.scheduled[id])
    }

    @Test fun refreshReappliesAStaleBedtimeRow() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        // Two hours after the scheduled wake: outside the missed-ring window, so it is moved to the next wake.
        now = wake!!.plusHours(2)
        wake = ZonedDateTime.of(2026, 12, 9, 7, 0, 0, 0, zone)
        bedtimeRepo.refreshBedtimeAlarm()
        assertEquals(wakeMs(wake!!), scheduler.scheduled[id])
        assertEquals(wakeMs(wake!!), dao.get(id)!!.lastScheduledAt)
    }

    @Test fun refreshLeavesABedtimeRowDueInThreeSeconds() = runTest {
        val id = bedtimeRepo.ensureBedtimeAlarm()
        val due = wake!!
        now = due.minusSeconds(3)
        wake = ZonedDateTime.of(2026, 12, 9, 7, 0, 0, 0, zone)
        bedtimeRepo.refreshBedtimeAlarm()
        assertEquals(wakeMs(due), scheduler.scheduled[id])
    }
}
