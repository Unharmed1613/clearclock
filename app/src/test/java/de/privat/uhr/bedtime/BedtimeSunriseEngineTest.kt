package de.privat.uhr.bedtime

import de.privat.uhr.alarm.FakeDao
import de.privat.uhr.alarm.FakeScheduler
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.core.bedtime.DisplayEffects
import de.privat.uhr.core.bedtime.nextWake
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class BedtimeSunriseEngineTest {
    private val zone = ZoneId.of("Europe/Berlin")
    // Thursday 17 Dec 2026; default night 23:00-07:00, sunrise 15 minutes.
    private var now = at(17, 22, 10)
    private val repo = BedtimeRepository(FakeBedtimeDao()) { zone }
    private val alarms = AlarmRepository(
        FakeDao(), FakeScheduler(),
        bedtimeWake = { n -> (repo.config.value ?: repo.load()).nextWake(n) },
    ) { now }
    private val dnd = FakeDnd()
    private val events = FakeEvents()
    private val engine = BedtimeEngine(repo, alarms, dnd, events) { now }
    private val grey = DisplayEffects(grayscale = true)

    private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone)
    private suspend fun enable() {
        repo.update { it.copy(enabled = true, sunrise = true, effects = grey) }
        engine.sync()
    }

    @Test fun syncPlansSunrise() = runTest {
        enable()
        assertEquals(at(18, 6, 45), events.at[BedtimeEvent.SUNRISE])
    }

    @Test fun sunriseOffCancelsEvent() = runTest {
        enable()
        engine.change { it.copy(sunrise = false) }
        assertNull(events.at[BedtimeEvent.SUNRISE])
    }

    @Test fun beginSunriseMarksHandled() = runTest {
        enable()
        now = at(18, 6, 45)
        assertEquals(at(18, 7, 0), engine.beginSunrise())
        assertEquals(at(18, 7, 0), repo.load().sunriseHandledWake)
        assertEquals(at(19, 6, 45), events.at[BedtimeEvent.SUNRISE])
    }

    @Test fun staleSunriseEventIsIgnored() = runTest {
        enable()
        assertNull(engine.beginSunrise())
        assertNull(repo.load().sunriseHandledWake)
    }

    @Test fun handledWakeIsForgottenAfterWake() = runTest {
        enable()
        now = at(18, 6, 45)
        engine.beginSunrise()
        now = at(18, 8, 0)
        engine.sync()
        assertNull(repo.load().sunriseHandledWake)
    }

    @Test fun alarmSwitchReplansSunrise() = runTest {
        enable()
        val id = alarms.bedtimeAlarm()!!.id
        alarms.setEnabled(id, false)
        engine.sync()
        assertNull(events.at[BedtimeEvent.SUNRISE])
        alarms.setEnabled(id, true)
        engine.sync()
        assertEquals(at(18, 6, 45), events.at[BedtimeEvent.SUNRISE])
    }

    @Test fun runningSnoozeHasNoSunrise() = runTest {
        enable()
        alarms.snooze(alarms.bedtimeAlarm()!!.id)
        engine.sync()
        assertNull(events.at[BedtimeEvent.SUNRISE])
    }

    @Test fun effectsOffPassedToModeDuringSunrise() = runTest {
        enable()
        now = at(18, 6, 30)
        engine.sync()
        assertEquals(grey, dnd.lastEffects)
        now = at(18, 6, 50)
        engine.sync()
        assertEquals("setActive(true)", dnd.calls.last())
        assertEquals(DisplayEffects(), dnd.lastEffects)
    }
}
