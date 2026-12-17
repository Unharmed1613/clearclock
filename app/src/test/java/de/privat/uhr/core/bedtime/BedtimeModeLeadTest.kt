package de.privat.uhr.core.bedtime

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The mode can start before bed time ("Starts"); 2026-12-14 is a Monday. */
class BedtimeModeLeadTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val base = BedtimeConfig(enabled = true)
    private val lead60 = base.copy(modeLeadMinutes = 60)

    private fun at(text: String): ZonedDateTime = LocalDateTime.parse(text).atZone(zone)

    private fun BedtimeConfig.with(day: DayOfWeek, setting: NightSetting) =
        copy(nights = nights + (day to setting))

    @Test fun windowCarriesModeStart() {
        val w = lead60.window(LocalDate.of(2026, 12, 14), zone)
        assertEquals(at("2026-12-14T22:00"), w.modeAt)
        assertEquals(at("2026-12-14T23:00"), w.bedAt)
        assertEquals(at("2026-12-15T07:00"), w.wakeAt)
    }

    @Test fun leadZeroStartsAtBedtime() {
        val w = base.window(LocalDate.of(2026, 12, 14), zone)
        assertEquals(w.bedAt, w.modeAt)
    }

    @Test fun activeNightFollowsModeStart() {
        assertNull(lead60.activeNight(at("2026-12-14T21:59")))
        assertNotNull(lead60.activeNight(at("2026-12-14T22:00")))
        assertNotNull(lead60.activeNight(at("2026-12-15T06:59")))
        assertNull(lead60.activeNight(at("2026-12-15T07:00")))
    }

    @Test fun reminderAtModeStartIsCarriedByStart() {
        val e = lead60.nextEvents(at("2026-12-14T12:00"))
        assertEquals(at("2026-12-14T22:00"), e.start)
        assertNull(e.reminder1)
        assertEquals(1, e.startReminder)
        assertEquals(at("2026-12-14T22:45"), e.reminder2)
        assertEquals(at("2026-12-15T07:00"), e.end)
    }

    @Test fun secondReminderAtModeStartIsCarried() {
        val cfg = base.copy(modeLeadMinutes = 15)
        val e = cfg.nextEvents(at("2026-12-14T12:00"))
        assertEquals(at("2026-12-14T22:45"), e.start)
        assertEquals(at("2026-12-14T22:00"), e.reminder1)
        assertNull(e.reminder2)
        assertEquals(2, e.startReminder)
    }

    @Test fun reminderBeforeModeStartStaysSeparate() {
        val cfg = base.copy(modeLeadMinutes = 30)
        val e = cfg.nextEvents(at("2026-12-14T12:00"))
        assertEquals(at("2026-12-14T22:00"), e.reminder1)
        assertEquals(at("2026-12-14T22:30"), e.start)
        assertEquals(at("2026-12-14T22:45"), e.reminder2)
        assertNull(e.startReminder)
        assertEquals(at("2026-12-15T07:00"), e.end)
    }

    @Test fun leadZeroCarriesNoReminder() {
        assertNull(base.nextEvents(at("2026-12-14T12:00")).startReminder)
    }

    @Test fun duringModeTheEndIsTheWakeAndNextStartIsTomorrow() {
        val e = lead60.nextEvents(at("2026-12-14T22:00"))
        assertEquals(at("2026-12-15T07:00"), e.end)
        assertEquals(at("2026-12-15T22:00"), e.start)
        assertEquals(at("2026-12-14T22:45"), e.reminder2)
    }

    @Test fun pausedSkippedEndedAndBedOffNightsHaveNoStart() {
        val now = at("2026-12-14T12:00")
        val next = at("2026-12-15T22:00")
        assertEquals(next, lead60.copy(skipped = LocalDate.of(2026, 12, 14)).nextEvents(now).start)
        assertEquals(next, lead60.copy(endedByHand = LocalDate.of(2026, 12, 14)).nextEvents(now).start)
        assertEquals(next, lead60.with(DayOfWeek.MONDAY, NightSetting(bedOn = false)).nextEvents(now).start)
        assertEquals(next, lead60.copy(pauseUntil = LocalDate.of(2026, 12, 16)).nextEvents(now).start)
        assertNull(lead60.copy(skipped = LocalDate.of(2026, 12, 14)).activeNight(at("2026-12-14T22:30")))
        assertNull(lead60.copy(pauseUntil = LocalDate.of(2026, 12, 16)).activeNight(at("2026-12-14T22:30")))
    }

    @Test fun tileIsActiveBetweenModeStartAndBedtime() {
        assertEquals(TileState.INACTIVE, lead60.tileState(at("2026-12-14T21:30")))
        assertEquals(TileState.ACTIVE, lead60.tileState(at("2026-12-14T22:30")))
    }

    @Test fun modeStartIsClampedToPreviousWake() {
        // Monday's night ends at 12:00 Tuesday; Tuesday's bed time 13:00 minus 2 h would overlap it.
        val cfg = base.copy(modeLeadMinutes = 120)
            .with(DayOfWeek.MONDAY, NightSetting(own = NightTimes(LocalTime.of(23, 0), LocalTime.of(12, 0))))
            .with(DayOfWeek.TUESDAY, NightSetting(own = NightTimes(LocalTime.of(13, 0), LocalTime.of(20, 0))))
        val w = cfg.window(LocalDate.of(2026, 12, 15), zone)
        assertEquals(at("2026-12-15T12:00"), w.modeAt)
        assertEquals(at("2026-12-15T13:00"), w.bedAt)
        assertEquals(LocalDate.of(2026, 12, 14), cfg.activeNight(at("2026-12-15T11:59"))?.evening)
        assertEquals(LocalDate.of(2026, 12, 15), cfg.activeNight(at("2026-12-15T12:00"))?.evening)
    }

    @Test fun leadIsIgnoredWithoutTheMode() {
        val w = lead60.copy(dnd = false).window(LocalDate.of(2026, 12, 14), zone)
        assertEquals(w.bedAt, w.modeAt)
    }

    @Test fun reducingLeadDuringRunningModeKeepsItOn() {
        val now = at("2026-12-14T22:30")
        val cfg = lead60.withModeLead(0, now)
        assertEquals(0, cfg.modeLeadMinutes)
        assertNotNull(cfg.activeNight(now))
        assertEquals(at("2026-12-15T07:00"), cfg.activeNight(now)?.wakeAt)
    }

    @Test fun changingLeadOutsideTheModeOnlyStoresIt() {
        val now = at("2026-12-14T20:00")
        assertEquals(lead60.copy(modeLeadMinutes = 30), lead60.withModeLead(30, now))
        assertEquals(base.copy(modeLeadMinutes = 60), base.withModeLead(60, now))
    }

    @Test fun bedAfterMidnightWithLeadBelongsToTheEvening() {
        val cfg = lead60.copy(default = NightTimes(LocalTime.of(0, 30), LocalTime.of(7, 0)))
        val now = at("2026-12-14T23:30")
        assertEquals(LocalDate.of(2026, 12, 14), cfg.activeNight(now)?.evening)
        assertEquals(LocalDate.of(2026, 12, 14), cfg.eveningForStartNow(now))
        val e = cfg.nextEvents(at("2026-12-14T12:00"))
        assertEquals(at("2026-12-14T23:30"), e.start)
        assertEquals(at("2026-12-15T07:00"), e.end)
        assertEquals(1, e.startReminder)
        assertNull(e.reminder1)
        assertEquals(at("2026-12-15T00:15"), e.reminder2)
    }

    @Test fun earlierReminderIsStaleAtStartOnlyWithoutLead() {
        assertTrue(base.reminderStaleAtStart(at("2026-12-14T23:00")))
        assertFalse(base.copy(modeLeadMinutes = 30).reminderStaleAtStart(at("2026-12-14T22:30")))
        assertTrue(base.reminderStaleAtStart(at("2026-12-14T20:00")))
    }

    @Test fun bedMovedLaterDuringRunningModeKeepsItOn() {
        val now = at("2026-12-14T22:20")
        val later = lead60.copy(default = NightTimes(LocalTime.of(23, 45), LocalTime.of(7, 0)))
        val kept = lead60.keepModeRunning(later, now)
        assertEquals(later.default, kept.default)
        assertEquals(at("2026-12-15T07:00"), kept.activeNight(now)?.wakeAt)
    }

    @Test fun explicitOffActionsStillEndTheRunningMode() {
        val now = at("2026-12-14T22:20")
        assertNull(lead60.keepModeRunning(lead60.copy(dnd = false), now).activeNight(now))
        assertNull(lead60.keepModeRunning(lead60.copy(enabled = false), now).activeNight(now))
        val bedOff = lead60.with(DayOfWeek.MONDAY, NightSetting(bedOn = false))
        assertNull(lead60.keepModeRunning(bedOff, now).activeNight(now))
        val paused = lead60.copy(pauseUntil = LocalDate.of(2026, 12, 16))
        assertNull(lead60.keepModeRunning(paused, now).activeNight(now))
        // Wake moved to a time that has already passed: the night is over.
        val woke = lead60.copy(default = NightTimes(LocalTime.of(21, 0), LocalTime.of(22, 10)))
        assertNull(lead60.keepModeRunning(woke, now).activeNight(now))
    }

    @Test fun changeOutsideRunningModeIsStoredAsIs() {
        val now = at("2026-12-14T20:00")
        val later = lead60.copy(default = NightTimes(LocalTime.of(23, 45), LocalTime.of(7, 0)))
        assertEquals(later, lead60.keepModeRunning(later, now))
    }
}
