package de.privat.uhr.bedtime

import de.privat.uhr.alarm.FakeDao
import de.privat.uhr.alarm.FakeDaysOffDao
import de.privat.uhr.alarm.FakeScheduler
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.data.DaysOffEntity
import de.privat.uhr.alarm.data.DaysOffRepository
import de.privat.uhr.core.alarm.DaysOff
import de.privat.uhr.core.bedtime.cardInfo
import de.privat.uhr.core.bedtime.nextWake
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Wired like Graph: the bedtime config carries the days off, and a change syncs the engine. */
class BedtimeDaysOffTest {
    private val zone = ZoneId.of("Europe/Berlin")
    // Thursday 17 Dec 2026; default night 23:00-07:00, reminders 60 and 15 minutes before.
    private var now = at(17, 22, 10)
    private val scheduler = FakeScheduler()
    private val dnd = FakeDnd()
    private val events = FakeEvents()
    private val repo: BedtimeRepository = BedtimeRepository(
        FakeBedtimeDao(),
        wakeDaysOff = { if (alarms.bedtimeAlarm()?.ringOnDaysOff == true) DaysOff.NONE else days.load() },
    ) { zone }
    private val alarms: AlarmRepository = AlarmRepository(
        FakeDao(), scheduler,
        bedtimeWake = { n -> (repo.config.value ?: repo.load()).nextWake(n) },
        daysOff = { days.load() },
    ) { now }
    private val engine: BedtimeEngine = BedtimeEngine(repo, alarms, dnd, events) { now }
    private val days: DaysOffRepository =
        DaysOffRepository(FakeDaysOffDao(), onChanged = { alarms.refreshRepeatingAlarms(); engine.sync() }) { now.toLocalDate() }

    private fun at(day: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone)
    private fun ms(z: ZonedDateTime) = z.toInstant().toEpochMilli()
    private fun day(d: Int) = LocalDate.of(2026, 12, d)
    private suspend fun enable() = engine.change { it.copy(enabled = true, sunrise = true) }
    private suspend fun off(first: Int, last: Int = first) =
        days.save(DaysOffEntity(firstEpochDay = day(first).toEpochDay(), lastEpochDay = day(last).toEpochDay()))
    private suspend fun scheduled() = scheduler.scheduled[alarms.bedtimeAlarm()!!.id]

    @Test fun morningOnADayOffHasNoAlarmAndNoSunrise() = runTest {
        enable()
        assertEquals(at(18, 6, 45), events.at[BedtimeEvent.SUNRISE])
        off(18)
        assertEquals(ms(at(19, 7)), scheduled())
        assertEquals(at(19, 6, 45), events.at[BedtimeEvent.SUNRISE])
    }

    @Test fun theMorningCountsNotTheEvening() = runTest {
        enable()
        off(17)
        assertEquals(ms(at(18, 7)), scheduled())
    }

    @Test fun remindersAndModeRunAsUsual() = runTest {
        enable()
        val before = events.at.filterKeys { it != BedtimeEvent.SUNRISE }
        off(18, 30)
        assertEquals(before, events.at.filterKeys { it != BedtimeEvent.SUNRISE })
        now = at(18, 1)
        engine.sync()
        assertEquals("setActive(true)", dnd.calls.last())
        assertEquals(at(18, 7), events.at[BedtimeEvent.END])
    }

    @Test fun rangeLongerThanTheUsualSearch() = runTest {
        enable()
        days.save(DaysOffEntity(firstEpochDay = day(18).toEpochDay(), lastEpochDay = LocalDate.of(2027, 2, 14).toEpochDay()))
        assertEquals(ms(ZonedDateTime.of(2027, 2, 15, 7, 0, 0, 0, zone)), scheduled())
    }

    @Test fun exceptionReschedulesTheAlarmAndTheCard() = runTest {
        enable()
        off(18, 20)
        assertEquals(ms(at(21, 7)), scheduled())
        alarms.setBedtimeRingsOnDaysOff(true)
        engine.sync()
        assertEquals(ms(at(18, 7)), scheduled())
        assertNull(repo.config.value!!.cardInfo(now).againFrom)
        alarms.setBedtimeRingsOnDaysOff(false)
        engine.sync()
        assertEquals(ms(at(21, 7)), scheduled())
    }

    @Test fun ringsOnlyOnAMorningNeitherPausedNorOff() = runTest {
        enable()
        engine.change { it.copy(pauseUntil = day(22)) }
        assertEquals(ms(at(22, 7)), scheduled())
        off(21, 23)
        assertEquals(ms(at(24, 7)), scheduled())
        val info = repo.config.value!!.cardInfo(now)
        assertEquals(day(24), info.againFrom)
        assertEquals(day(22), info.pausedUntil)
    }

    @Test fun cardSaysAgainOnlyWhenTheNextRingIsDropped() = runTest {
        enable()
        off(20)
        assertNull(repo.config.value!!.cardInfo(now).againFrom)
        off(18)
        assertEquals(day(19), repo.config.value!!.cardInfo(now).againFrom)
    }

    @Test fun runningSnoozeStays() = runTest {
        enable()
        now = at(18, 7)
        val id = alarms.bedtimeAlarm()!!.id
        alarms.onRang(id)
        alarms.snooze(id)
        off(18, 19)
        assertEquals(ms(at(18, 7, 10)), scheduled())
        now = at(18, 7, 10)
        alarms.onRang(id)
        assertEquals(ms(at(20, 7)), scheduled())
    }

    @Test fun switchedOffAlarmStaysOff() = runTest {
        enable()
        alarms.setEnabled(alarms.bedtimeAlarm()!!.id, false)
        off(18)
        assertFalse(alarms.bedtimeAlarm()!!.enabled)
        assertTrue(scheduler.scheduled.isEmpty())
    }
}
