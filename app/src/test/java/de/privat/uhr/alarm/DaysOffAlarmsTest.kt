package de.privat.uhr.alarm

import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.data.DaysOffDao
import de.privat.uhr.alarm.data.DaysOffEntity
import de.privat.uhr.alarm.data.DaysOffRepository
import de.privat.uhr.alarm.schedule.RescheduleAll
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class FakeDaysOffDao : DaysOffDao {
    val rows = mutableMapOf<Long, DaysOffEntity>()
    private var nextId = 1L
    override fun observeAll(): Flow<List<DaysOffEntity>> = error("unused")
    override suspend fun getAll() = rows.values.toList()
    override suspend fun upsert(entry: DaysOffEntity) {
        val id = if (entry.id == 0L) nextId++ else entry.id
        rows[id] = entry.copy(id = id)
    }
    override suspend fun delete(id: Long) { rows.remove(id) }
    override suspend fun deleteEndedBefore(beforeEpochDay: Long) { rows.values.removeAll { it.lastEpochDay < beforeEpochDay } }
}

/** Days off and alarms for a date in the repository and in RescheduleAll. */
class DaysOffAlarmsTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private var now = dec(7, 8)
    private val dao = FakeDao()
    private val scheduler = FakeScheduler()
    private val daysDao = FakeDaysOffDao()
    private val repo: AlarmRepository = AlarmRepository(dao, scheduler, daysOff = { days.load() }) { now }
    private val days: DaysOffRepository = DaysOffRepository(daysDao, onChanged = { repo.refreshRepeatingAlarms() }) { now.toLocalDate() }

    private val daily = 0b1111111
    // 7 Dec 2026 is a Monday.
    private fun dec(d: Int, h: Int, m: Int = 0, zone: ZoneId = berlin) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, zone)
    private fun ms(z: ZonedDateTime) = z.toInstant().toEpochMilli()
    private fun day(d: Int) = LocalDate.of(2026, 12, d)
    private fun entry(first: Int, last: Int = first) = DaysOffEntity(firstEpochDay = day(first).toEpochDay(), lastEpochDay = day(last).toEpochDay())
    private fun dated(d: Int, h: Int, m: Int = 0) = AlarmEntity(hour = h, minute = m, dateEpochDay = day(d).toEpochDay())

    private val rung = mutableListOf<Long>()
    private val missed = mutableListOf<Long>()
    private suspend fun reschedule(whileAppOpens: Boolean = false) =
        RescheduleAll(repo, onRingNow = { rung += it; repo.ringLate(it) }, onMissed = { missed += it.id }, whileAppOpens = whileAppOpens)()

    @Test fun addingAndRemovingDaysOffMovesRepeatingAlarms() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 7, minute = 0, days = daily))
        days.save(entry(8, 10))
        assertEquals(ms(dec(11, 7)), scheduler.scheduled[id])
        assertTrue(dao.get(id)!!.enabled)
        days.delete(daysDao.rows.keys.single())
        assertEquals(ms(dec(8, 7)), scheduler.scheduled[id])
    }

    @Test fun exceptionRingsOnDaysOff() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 7, minute = 0, days = daily, ringOnDaysOff = true))
        days.save(entry(8, 10))
        assertEquals(ms(dec(8, 7)), scheduler.scheduled[id])
        assertEquals(ms(dec(8, 7)), repo.triggerFor(dao.get(id)!!, off = days.load()))
    }

    @Test fun oneTimeAlarmsIgnoreDaysOff() = runTest {
        val plain = repo.upsert(AlarmEntity(hour = 7, minute = 0))
        val dated = repo.upsert(dated(9, 7))
        days.save(entry(7, 20))
        assertEquals(ms(dec(8, 7)), scheduler.scheduled[plain])
        assertEquals(ms(dec(9, 7)), scheduler.scheduled[dated])
    }

    @Test fun alarmsThatAreOffStayOff() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 7, minute = 0, days = daily, enabled = false))
        days.save(entry(8))
        assertNull(scheduler.scheduled[id])
        assertFalse(dao.get(id)!!.enabled)
    }

    @Test fun ringingAdvancesPastDaysOff() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0, days = daily))
        days.save(entry(8, 9))
        now = dec(7, 9)
        repo.onRang(id)
        assertEquals(ms(dec(10, 9)), scheduler.scheduled[id])
    }

    @Test fun runningSnoozeSurvivesANewDayOff() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 8, minute = 0, days = daily))
        repo.snooze(id)
        days.save(entry(7, 9))
        assertEquals(ms(dec(7, 8, 10)), scheduler.scheduled[id])
        now = dec(7, 8, 10)
        repo.onRang(id)
        assertEquals(ms(dec(10, 8)), scheduler.scheduled[id])
    }

    @Test fun newDayOffLeavesAnAlarmThatIsGoingOff() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0, days = daily))
        now = dec(7, 9).minusSeconds(3)
        days.save(entry(7))
        assertEquals(ms(dec(7, 9)), scheduler.scheduled[id])
        now = dec(7, 9).plusSeconds(1)
        days.save(entry(8))
        assertEquals(ms(dec(7, 9)), scheduler.scheduled[id])
    }

    @Test fun lateRingIsKeptByEverythingThatFollows() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 9, minute = 0, days = daily))
        now = dec(7, 9, 30)
        reschedule()
        val late = scheduler.scheduled[id]
        assertEquals(ms(now) + 2_000, late)
        // Boot sends several broadcasts, the app may open, days off may change: all before it has rung.
        now = now.plusSeconds(1)
        reschedule()
        reschedule(whileAppOpens = true)
        days.save(entry(7, 9))
        assertEquals(late, scheduler.scheduled[id])
        assertEquals(listOf(id), rung)
    }

    @Test fun closingTheAppRightAfterRemovingStillMovesTheAlarm() = runTest {
        val id = repo.upsert(AlarmEntity(hour = 7, minute = 0, days = daily))
        var caller: Job? = null
        val slow = DaysOffRepository(daysDao, onChanged = { caller?.cancel(); yield(); repo.refreshRepeatingAlarms() }) { now.toLocalDate() }
        slow.save(entry(8, 20))
        assertEquals(ms(dec(21, 7)), scheduler.scheduled[id])
        caller = launch(start = CoroutineStart.LAZY) { slow.delete(daysDao.rows.keys.single()) }
        caller.join()
        assertTrue(caller.isCancelled)
        assertEquals(ms(dec(8, 7)), scheduler.scheduled[id])
    }

    @Test fun prunedOnlyWhenLongOver() = runTest {
        days.save(entry(4))
        days.save(entry(5))
        days.save(entry(6, 8))
        days.prune()
        assertEquals(listOf(day(5), day(8)), days.load().spans.map { it.last })
    }

    // --- Alarms for a date ---

    @Test fun datedAlarmRingsOnItsDateAndSwitchesOff() = runTest {
        val id = repo.upsert(dated(20, 6, 30))
        assertEquals(ms(dec(20, 6, 30)), scheduler.scheduled[id])
        now = dec(20, 6, 30)
        repo.onRang(id)
        assertFalse(dao.get(id)!!.enabled)
        assertNull(scheduler.scheduled[id])
    }

    @Test fun switchingOnAfterTheDateRemovesIt() = runTest {
        val id = repo.upsert(dated(8, 7))
        now = dec(8, 7)
        repo.onRang(id)
        now = dec(10, 12)
        repo.setEnabled(id, true)
        assertNull(dao.get(id)!!.date)
        assertEquals(ms(dec(11, 7)), scheduler.scheduled[id])
    }

    @Test fun switchingOffAndOnBeforeTheDateKeepsIt() = runTest {
        val id = repo.upsert(dated(20, 7))
        repo.setEnabled(id, false)
        assertNull(scheduler.scheduled[id])
        repo.setEnabled(id, true)
        assertEquals(ms(dec(20, 7)), scheduler.scheduled[id])
    }

    @Test fun datedAlarmCanSnooze() = runTest {
        val id = repo.upsert(dated(8, 7))
        now = dec(8, 7)
        repo.onRang(id)
        repo.snooze(id)
        assertEquals(ms(dec(8, 7, 10)), scheduler.scheduled[id])
        now = dec(8, 7, 5)
        reschedule()
        assertEquals(ms(dec(8, 7, 10)), scheduler.scheduled[id])
        assertEquals(emptyList<Long>(), rung)
    }

    @Test fun restoredAfterItsMomentRingsAtOnceOrShowsAsOff() = runTest {
        val justOver = repo.upsert(dated(7, 7, 59))
        assertEquals(ms(dec(7, 7, 59)), scheduler.scheduled[justOver])
        val longOver = repo.upsert(dated(6, 7))
        assertNull(scheduler.scheduled[longOver])
        assertFalse(dao.get(longOver)!!.enabled)
    }

    @Test fun flyingEastPastTheMomentNotifies() = runTest {
        val id = repo.upsert(dated(7, 12))
        // Berlin 08:00 is Tokyo 16:00: noon is over there, the stored instant is still four hours ahead.
        now = now.withZoneSameInstant(ZoneId.of("Asia/Tokyo"))
        reschedule()
        assertEquals(listOf(id), missed)
        assertFalse(dao.get(id)!!.enabled)
    }

    @Test fun flyingEastJustPastTheMomentRingsNow() = runTest {
        val id = repo.upsert(dated(7, 8, 45))
        // Berlin 08:00 is Athens 09:00.
        now = now.withZoneSameInstant(ZoneId.of("Europe/Athens"))
        reschedule()
        assertEquals(listOf(id), rung)
        assertEquals(ms(now) + 2_000, scheduler.scheduled[id])
    }

    @Test fun flyingWestWithThePhoneOffStillRingsAtLocalTime() = runTest {
        val id = repo.upsert(dated(7, 9))
        // 10:00 in Berlin, the old instant is over; in New York it is 04:00.
        val ny = ZoneId.of("America/New_York")
        now = dec(7, 10).withZoneSameInstant(ny)
        reschedule()
        assertEquals(emptyList<Long>(), rung + missed)
        assertEquals(ms(dec(7, 9, zone = ny)), scheduler.scheduled[id])
    }
}
