package de.privat.uhr.bedtime

import de.privat.uhr.alarm.FakeDao
import de.privat.uhr.alarm.FakeScheduler
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.bedtime.data.toConfig
import de.privat.uhr.bedtime.data.toEntities
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.NightSetting
import de.privat.uhr.core.bedtime.NightTimes
import de.privat.uhr.core.bedtime.nextWake
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class BedtimeModeLeadEngineTest {
    private val zone = ZoneId.of("Europe/Berlin")
    // Thursday 17 Dec 2026; default night 23:00-07:00, reminders 60 and 15 minutes before.
    private var now = at(17, 12, 0)
    private val repo = BedtimeRepository(FakeBedtimeDao()) { zone }
    private val alarms = AlarmRepository(
        FakeDao(), FakeScheduler(),
        bedtimeWake = { n -> (repo.config.value ?: repo.load()).nextWake(n) },
    ) { now }
    private val dnd = FakeDnd()
    private val events = FakeEvents()
    private val engine = BedtimeEngine(repo, alarms, dnd, events) { now }

    private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone)
    private fun lastSetActive() = dnd.calls.last { it.startsWith("setActive") }

    @Test fun startCarriesTheReminderAtTheSameInstant() = runTest {
        engine.change { it.copy(enabled = true, modeLeadMinutes = 60) }
        assertEquals(at(17, 22, 0), events.at[BedtimeEvent.START])
        assertEquals(1, events.startReminder)
        assertNull(events.at[BedtimeEvent.REMINDER_1])
        assertEquals(at(17, 22, 45), events.at[BedtimeEvent.REMINDER_2])
        now = at(17, 22, 0)
        engine.sync()
        assertEquals("setActive(true)", lastSetActive())
        assertEquals(at(18, 7, 0), events.at[BedtimeEvent.END])
        assertEquals(at(18, 22, 0), events.at[BedtimeEvent.START])
    }

    @Test fun startWithoutLeadCarriesNothing() = runTest {
        engine.change { it.copy(enabled = true) }
        assertEquals(at(17, 23, 0), events.at[BedtimeEvent.START])
        assertNull(events.startReminder)
        assertEquals(at(17, 22, 0), events.at[BedtimeEvent.REMINDER_1])
    }

    @Test fun reducingLeadWhileModeRunsNeverSwitchesItOffAndOnAgain() = runTest {
        engine.change { it.copy(enabled = true, modeLeadMinutes = 60) }
        now = at(17, 22, 30)
        engine.sync()
        assertEquals("setActive(true)", lastSetActive())
        val on = dnd.calls.size
        engine.setModeLead(0)
        assertEquals(0, repo.load().modeLeadMinutes)
        assertFalse(dnd.calls.drop(on).contains("setActive(false)"))
        now = at(17, 23, 0)
        engine.sync()
        assertFalse(dnd.calls.drop(on).contains("setActive(false)"))
        now = at(18, 7, 0)
        engine.sync()
        assertEquals("setActive(false)", lastSetActive())
    }

    @Test fun leadSurvivesStorage() {
        val config = BedtimeConfig(enabled = true, modeLeadMinutes = 120)
        val (settings, nights) = config.toEntities(zenRuleId = null, filterSetByUs = false)
        assertEquals(120, settings.modeLeadMinutes)
        assertEquals(config, toConfig(settings, nights, zone))
    }

    @Test fun bedMovedLaterDuringRunningModeKeepsItOn() = runTest {
        engine.change { it.copy(enabled = true, modeLeadMinutes = 60) }
        now = at(17, 22, 20)
        engine.sync()
        assertEquals("setActive(true)", lastSetActive())
        val on = dnd.calls.size
        engine.change { it.copy(default = NightTimes(LocalTime.of(23, 45), LocalTime.of(7, 0))) }
        assertFalse(dnd.calls.drop(on).contains("setActive(false)"))
        now = at(17, 22, 45)
        engine.sync()
        assertFalse(dnd.calls.drop(on).contains("setActive(false)"))
    }

    @Test fun dndSwitchedOffDuringRunningModeEndsIt() = runTest {
        engine.change { it.copy(enabled = true, modeLeadMinutes = 60) }
        now = at(17, 22, 20)
        engine.sync()
        engine.change { it.copy(dnd = false) }
        assertEquals("remove", dnd.calls.last())
    }

    @Test fun nightSwitchedOffDuringRunningModeEndsIt() = runTest {
        engine.change { it.copy(enabled = true, modeLeadMinutes = 60) }
        now = at(17, 22, 20)
        engine.sync()
        engine.change { it.copy(nights = it.nights + (DayOfWeek.THURSDAY to NightSetting(bedOn = false))) }
        assertEquals("setActive(false)", lastSetActive())
    }
}
