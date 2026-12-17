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

class BedtimeScheduleTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val base = BedtimeConfig(enabled = true)

    private fun at(text: String): ZonedDateTime = LocalDateTime.parse(text).atZone(zone)

    private fun BedtimeConfig.with(day: DayOfWeek, setting: NightSetting) =
        copy(nights = nights + (day to setting))

    @Test fun nightBeforeMidnight() {
        val w = base.window(LocalDate.of(2026, 12, 14), zone)
        assertEquals(at("2026-12-14T23:00"), w.bedAt)
        assertEquals(at("2026-12-15T07:00"), w.wakeAt)
    }

    @Test fun bedtimeAfterMidnightBelongsToEvening() {
        val cfg = base.with(DayOfWeek.FRIDAY, NightSetting(own = NightTimes(LocalTime.of(0, 30), LocalTime.of(9, 0))))
        val w = cfg.window(LocalDate.of(2026, 12, 18), zone)
        assertEquals(at("2026-12-19T00:30"), w.bedAt)
        assertEquals(at("2026-12-19T09:00"), w.wakeAt)
    }

    @Test fun nextWakeSkipsNightWithAlarmOff() {
        val cfg = base.with(DayOfWeek.SUNDAY, NightSetting(alarmOn = false))
        assertEquals(at("2026-12-22T07:00"), cfg.nextWake(at("2026-12-20T12:00")))
    }

    @Test fun nextWakeIgnoresSkippedNight() {
        val cfg = base.copy(skipped = LocalDate.of(2026, 12, 14))
        assertEquals(at("2026-12-15T07:00"), cfg.nextWake(at("2026-12-14T22:00")))
    }

    @Test fun pauseUntilMondayRingsMondayMorning() {
        val cfg = base.copy(pauseUntil = LocalDate.of(2027, 1, 4))
        assertEquals(at("2027-01-04T07:00"), cfg.nextWake(at("2026-12-30T12:00")))
        assertNull(cfg.activeNight(at("2027-01-02T23:30")))
        assertNotNull(cfg.activeNight(at("2027-01-03T23:30")))
    }

    @Test fun wakeAcrossDstSpringForward() {
        val cfg = base.with(DayOfWeek.SATURDAY, NightSetting(own = NightTimes(LocalTime.of(1, 30), LocalTime.of(2, 30))))
        val w = cfg.window(LocalDate.of(2027, 3, 27), zone)
        assertEquals("2027-03-28T03:30+02:00", w.wakeAt.toOffsetDateTime().toString())
    }

    @Test fun wakeInRepeatedHourUsesEarlierOffset() {
        val cfg = base.with(DayOfWeek.SATURDAY, NightSetting(own = NightTimes(LocalTime.of(0, 0), LocalTime.of(2, 30))))
        val w = cfg.window(LocalDate.of(2026, 10, 24), zone)
        assertEquals("+02:00", w.wakeAt.offset.toString())
    }

    @Test fun activeNightOnlyInsideWindow() {
        assertNull(base.activeNight(at("2026-12-14T22:59")))
        assertEquals(LocalDate.of(2026, 12, 14), base.activeNight(at("2026-12-14T23:00"))?.evening)
        assertEquals(LocalDate.of(2026, 12, 14), base.activeNight(at("2026-12-15T06:59"))?.evening)
        assertNull(base.activeNight(at("2026-12-15T07:00")))
    }

    @Test fun endedByHandKeepsModeOffButNotAlarm() {
        val cfg = base.copy(endedByHand = LocalDate.of(2026, 12, 14))
        val now = at("2026-12-15T01:00")
        assertNull(cfg.activeNight(now))
        assertEquals(at("2026-12-15T07:00"), cfg.nextWake(now))
    }

    @Test fun startNowAt14BelongsToTonight() {
        val cfg = base.copy(startedEarlyAt = at("2026-12-14T14:00"))
        val night = cfg.activeNight(at("2026-12-14T14:01"))
        assertEquals(LocalDate.of(2026, 12, 14), night?.evening)
        assertEquals(at("2026-12-15T07:00"), night?.wakeAt)
    }

    @Test fun startNowAt03BelongsToLastNight() {
        assertEquals(LocalDate.of(2026, 12, 14), base.eveningForStartNow(at("2026-12-15T03:00")))
    }

    @Test fun startNowOnNightWithBedOff() {
        val cfg = base.with(DayOfWeek.MONDAY, NightSetting(bedOn = false))
            .copy(startedEarlyAt = at("2026-12-14T22:00"))
        assertNotNull(cfg.activeNight(at("2026-12-14T22:30")))
        assertNotNull(cfg.activeNight(at("2026-12-15T06:59")))
        assertNull(cfg.activeNight(at("2026-12-15T07:00")))
    }

    @Test fun remindersAtStages() {
        val e = base.nextEvents(at("2026-12-14T12:00"))
        assertEquals(at("2026-12-14T22:00"), e.reminder1)
        assertEquals(at("2026-12-14T22:45"), e.reminder2)
        assertEquals(at("2026-12-14T23:00"), e.start)
        assertEquals(at("2026-12-15T07:00"), e.end)
    }

    @Test fun passedReminderIsNotRepeated() {
        val e = base.nextEvents(at("2026-12-14T22:30"))
        assertEquals(at("2026-12-15T22:00"), e.reminder1)
        assertEquals(at("2026-12-14T22:45"), e.reminder2)
    }

    @Test fun scheduleChangedDuringNightEndsModeAtNewWake() {
        val now = at("2026-12-15T03:00")
        val shorter = base.with(DayOfWeek.MONDAY, NightSetting(own = NightTimes(LocalTime.of(23, 0), LocalTime.of(5, 0))))
        assertEquals(at("2026-12-15T05:00"), shorter.activeNight(now)?.wakeAt)
        val bedOff = base.with(DayOfWeek.MONDAY, NightSetting(bedOn = false))
        assertNull(bedOff.activeNight(now))
    }

    @Test fun disabledConfigHasNoEvents() {
        val cfg = base.copy(enabled = false)
        val now = at("2026-12-14T12:00")
        assertNull(cfg.nextWake(now))
        assertEquals(BedtimeEvents(null, null, null, null), cfg.nextEvents(now))
    }

    @Test fun chargingHint() {
        assertTrue(needsChargingHint(29, false))
        assertFalse(needsChargingHint(30, false))
        assertFalse(needsChargingHint(10, true))
    }

    @Test fun lateReminderIsDropped() {
        val planned = at("2026-12-14T22:00").toInstant().toEpochMilli()
        assertTrue(shouldShowReminder(planned, planned + 5 * 60_000))
        assertFalse(shouldShowReminder(planned, planned + 6 * 60_000))
        assertTrue(shouldShowReminder(planned, planned - 1))
    }

    @Test fun longPauseStillFindsFirstMorningAfter() {
        val cfg = base.copy(pauseUntil = LocalDate.of(2027, 1, 11))
        val now = at("2026-12-14T12:00")
        assertEquals(at("2027-01-11T07:00"), cfg.nextWake(now))
        assertEquals(at("2027-01-10T23:00"), cfg.nextEvents(now).start)
    }

    @Test fun endedByHandNightHasNoLaterEvents() {
        val cfg = base.copy(endedByHand = LocalDate.of(2026, 12, 14))
        val e = cfg.nextEvents(at("2026-12-14T15:00"))
        assertEquals(at("2026-12-15T22:00"), e.reminder1)
        assertEquals(at("2026-12-15T23:00"), e.start)
    }
}
