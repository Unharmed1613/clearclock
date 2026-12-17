package de.privat.uhr.bedtime

import de.privat.uhr.alarm.FakeDao
import de.privat.uhr.alarm.FakeScheduler
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.core.bedtime.nextWake
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class BedtimeEngineTest {
    private val zone = ZoneId.of("Europe/Berlin")
    // Thursday 17 Dec 2026; default night 23:00-07:00, reminders 60 and 15 minutes before.
    private var now = at(17, 22, 10)
    private val repo = BedtimeRepository(FakeBedtimeDao()) { zone }
    private val alarmDao = FakeDao()
    private val scheduler = FakeScheduler()
    private val alarms = AlarmRepository(
        alarmDao, scheduler,
        bedtimeWake = { n -> (repo.config.value ?: repo.load()).nextWake(n) },
    ) { now }
    private val dnd = FakeDnd()
    private val events = FakeEvents()
    private val engine = BedtimeEngine(repo, alarms, dnd, events) { now }

    private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone)
    private fun ms(z: ZonedDateTime) = z.toInstant().toEpochMilli()
    private suspend fun enable() = repo.update { it.copy(enabled = true) }
    private fun lastSetActive() = dnd.calls.last { it.startsWith("setActive") }

    @Test fun bootInsideNightTurnsModeOn() = runTest {
        enable()
        now = at(18, 1, 0)
        engine.sync()
        assertEquals("setActive(true)", lastSetActive())
        assertEquals(at(18, 7, 0), events.at[BedtimeEvent.END])
    }

    @Test fun bootAfterWakeTurnsModeOff() = runTest {
        enable()
        now = at(18, 7, 30)
        engine.sync()
        assertEquals("setActive(false)", lastSetActive())
        assertEquals(at(19, 7, 0), events.at[BedtimeEvent.END])
        assertEquals(at(18, 23, 0), events.at[BedtimeEvent.START])
    }

    @Test fun skipTonightDropsModeAndRemindersButKeepsAlarm() = runTest {
        enable()
        engine.sync()
        assertEquals(at(17, 22, 45), events.at[BedtimeEvent.REMINDER_2])
        engine.skipTonight()
        assertEquals(at(18, 22, 45), events.at[BedtimeEvent.REMINDER_2])
        assertEquals(at(18, 23, 0), events.at[BedtimeEvent.START])
        val row = alarms.bedtimeAlarm()!!
        assertEquals(ms(at(18, 7, 0)), row.lastScheduledAt)
        assertEquals(ms(at(18, 7, 0)), scheduler.scheduled[row.id])
        now = at(17, 23, 30)
        engine.sync()
        assertEquals("setActive(false)", lastSetActive())
    }

    @Test fun endedByUserIsNotRestartedThatNight() = runTest {
        enable()
        now = at(17, 23, 30)
        engine.sync()
        assertEquals("setActive(true)", lastSetActive())
        engine.onEndedByUser()
        now = at(18, 2, 0)
        engine.sync()
        assertEquals("setActive(false)", lastSetActive())
        val firstOff = dnd.calls.indexOf("setActive(false)")
        assertFalse(dnd.calls.drop(firstOff).contains("setActive(true)"))
        // The wake-up alarm is not touched.
        assertEquals(ms(at(18, 7, 0)), scheduler.scheduled[alarms.bedtimeAlarm()!!.id])
    }

    @Test fun disablingBedtimeRemovesModeAndAlarm() = runTest {
        enable()
        engine.sync()
        assertNotNull(alarms.bedtimeAlarm())
        engine.change { it.copy(enabled = false) }
        assertTrue("remove" in dnd.calls)
        assertNull(alarms.bedtimeAlarm())
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(events.at.values.all { it == null })
    }

    @Test fun flagsClearedAfterTheirNight() = runTest {
        repo.update {
            it.copy(
                enabled = true,
                skipped = LocalDate.of(2026, 12, 16),
                endedByHand = LocalDate.of(2026, 12, 16),
                startedEarlyAt = at(16, 21, 0),
            )
        }
        now = at(17, 8, 0)
        engine.sync()
        val c = repo.load()
        assertNull(c.skipped)
        assertNull(c.endedByHand)
        assertNull(c.startedEarlyAt)
    }

    @Test fun flagsOfTheRunningNightStay() = runTest {
        repo.update { it.copy(enabled = true, skipped = LocalDate.of(2026, 12, 17)) }
        now = at(18, 2, 0)
        engine.sync()
        assertEquals(LocalDate.of(2026, 12, 17), repo.load().skipped)
    }

    @Test fun dndSwitchedOffRemovesRuleButKeepsAlarm() = runTest {
        enable()
        now = at(17, 23, 30)
        engine.sync()
        engine.change { it.copy(dnd = false) }
        assertEquals("remove", dnd.calls.last())
        assertEquals(ms(at(18, 7, 0)), scheduler.scheduled[alarms.bedtimeAlarm()!!.id])
    }

    @Test fun withoutAccessTheModeIsNeverTurnedOn() = runTest {
        enable()
        dnd.access = false
        now = at(18, 1, 0)
        engine.sync()
        assertFalse("setActive(true)" in dnd.calls)
    }

    @Test fun startNowTurnsModeOnUntilWake() = runTest {
        enable()
        now = at(17, 21, 0)
        engine.startNow()
        assertEquals("setActive(true)", lastSetActive())
        assertEquals(at(18, 7, 0), events.at[BedtimeEvent.END])
        // Tonight's reminders and start are dropped.
        assertEquals(at(18, 22, 0), events.at[BedtimeEvent.REMINDER_1])
        assertEquals(at(18, 23, 0), events.at[BedtimeEvent.START])
    }

    @Test fun endTonightKeepsTheAlarm() = runTest {
        enable()
        now = at(18, 0, 30)
        engine.sync()
        engine.endTonight()
        assertEquals("setActive(false)", lastSetActive())
        assertEquals(LocalDate.of(2026, 12, 17), repo.load().endedByHand)
        assertEquals(ms(at(18, 7, 0)), scheduler.scheduled[alarms.bedtimeAlarm()!!.id])
    }

    @Test fun deactivationWhileTheModeIsOnIsNotAUserEnd() = runTest {
        enable()
        now = at(17, 23, 30)
        engine.sync()
        // Android 17 reports our own rule update as a deactivation; by then the mode is already back on.
        dnd.systemOn = true
        engine.onEndedByUser()
        assertNull(repo.load().endedByHand)
        assertEquals("setActive(true)", lastSetActive())
    }

    @Test fun userEndOutsideANightChangesNothing() = runTest {
        enable()
        now = at(18, 7, 0)
        engine.onEndedByUser()
        assertNull(repo.load().endedByHand)
    }

    @Test fun syncAtWakeTimeLeavesTheAlarmThatIsGoingOff() = runTest {
        enable()
        now = at(17, 23, 30)
        engine.sync()
        val id = alarms.bedtimeAlarm()!!.id
        // The END event and the alarm fire at the same moment; the ring path moves the alarm on, not sync.
        now = at(18, 7, 0).plusNanos(500_000_000)
        engine.sync()
        assertEquals(ms(at(18, 7, 0)), scheduler.scheduled[id])
        assertEquals("setActive(false)", lastSetActive())
    }

    @Test fun syncKeepsAMissedAlarmThatRingsNow() = runTest {
        enable()
        engine.sync()
        val id = alarms.bedtimeAlarm()!!.id
        // Phone was off at 07:00; RescheduleAll asked the alarm to ring in 2 s without touching the row.
        now = at(18, 7, 10)
        scheduler.schedule(id, ms(now) + 2_000)
        engine.sync()
        assertEquals(ms(now) + 2_000, scheduler.scheduled[id])
    }

    @Test fun aFailingModeCallNeitherEscapesNorCostsTheAlarm() = runTest {
        enable()
        dnd.failNextActivation = true
        now = at(18, 1, 0)
        engine.sync()
        assertEquals(ms(at(18, 7, 0)), scheduler.scheduled[alarms.bedtimeAlarm()!!.id])
        assertEquals(at(18, 7, 0), events.at[BedtimeEvent.END])
        now = at(18, 7, 30)
        engine.sync()
        assertEquals("setActive(false)", lastSetActive())
    }
}
