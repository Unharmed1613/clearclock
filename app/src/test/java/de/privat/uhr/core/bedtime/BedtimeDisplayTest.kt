package de.privat.uhr.core.bedtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class BedtimeDisplayTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val base = BedtimeConfig(enabled = true)
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test fun nightsStartOnTheLocaleFirstDayOfWeek() {
        assertEquals(DayOfWeek.entries.toList(), nightOrder(DayOfWeek.MONDAY))
        val sundayFirst = nightOrder(DayOfWeek.SUNDAY)
        assertEquals(DayOfWeek.SUNDAY, sundayFirst.first())
        assertEquals(DayOfWeek.SATURDAY, sundayFirst.last())
        assertEquals(7, sundayFirst.toSet().size)
    }

    @Test fun nightEndsOnTheNextDay() {
        assertEquals(DayOfWeek.TUESDAY, morningOf(DayOfWeek.MONDAY))
        assertEquals(DayOfWeek.MONDAY, morningOf(DayOfWeek.SUNDAY))
    }

    @Test fun sleepDurationAcrossMidnight() {
        assertEquals(Duration.ofHours(8), sleepDuration(NightTimes(t(23), t(7))))
        assertEquals(Duration.ofMinutes(8 * 60 + 30), sleepDuration(NightTimes(t(0, 30), t(9))))
        assertEquals(Duration.ofHours(10), sleepDuration(NightTimes(t(22), t(8))))
    }

    @Test fun sleepDurationOfEqualTimesIsAFullDay() {
        assertEquals(Duration.ofHours(24), sleepDuration(NightTimes(t(7), t(7))))
    }

    @Test fun timesEqualToTheDefaultAreNotOwnTimes() {
        val default = NightTimes(t(23), t(7))
        assertNull(ownTimes(NightTimes(t(23), t(7)), default))
        assertEquals(NightTimes(t(0, 30), t(9)), ownTimes(NightTimes(t(0, 30), t(9)), default))
    }

    @Test fun nightIsChangedOnlyWithOwnTimes() {
        val cfg = base.copy(nights = base.nights + (DayOfWeek.FRIDAY to NightSetting(own = NightTimes(t(0, 30), t(9)))))
        assertTrue(cfg.isChanged(DayOfWeek.FRIDAY))
        assertFalse(cfg.isChanged(DayOfWeek.MONDAY))
    }

    @Test fun nightWithBothSwitchesOffIsOff() {
        val cfg = base.copy(
            nights = base.nights +
                (DayOfWeek.SATURDAY to NightSetting(bedOn = false, alarmOn = false)) +
                (DayOfWeek.SUNDAY to NightSetting(bedOn = true, alarmOn = false)),
        )
        assertTrue(cfg.isOff(DayOfWeek.SATURDAY))
        assertFalse(cfg.isOff(DayOfWeek.SUNDAY))
        assertFalse(cfg.isOff(DayOfWeek.MONDAY))
    }

    @Test fun pauseShowsUntilItsDateIsReached() {
        val cfg = base.copy(pauseUntil = LocalDate.of(2027, 1, 5))
        assertEquals(LocalDate.of(2027, 1, 5), cfg.activePause(LocalDate.of(2026, 12, 20)))
        assertEquals(LocalDate.of(2027, 1, 5), cfg.activePause(LocalDate.of(2027, 1, 4)))
        assertNull(cfg.activePause(LocalDate.of(2027, 1, 5)))
        assertNull(base.activePause(LocalDate.of(2026, 12, 20)))
    }

    @Test fun pauseDateMustLieAfterToday() {
        val today = LocalDate.of(2026, 12, 17)
        assertFalse(isSelectablePauseDate(today, today))
        assertFalse(isSelectablePauseDate(today.minusDays(1), today))
        assertTrue(isSelectablePauseDate(today.plusDays(1), today))
    }

    @Test fun cardShowsNextWake() {
        val now = LocalDateTime.parse("2026-12-17T12:00").atZone(zone)
        val info = base.cardInfo(now)
        assertEquals(LocalDateTime.parse("2026-12-18T07:00").atZone(zone), info.wake)
        assertNull(info.pausedUntil)
    }

    @Test fun pausedCardShowsPauseAndTheFirstWakeAfterIt() {
        val now = LocalDateTime.parse("2026-12-17T12:00").atZone(zone)
        val info = base.copy(pauseUntil = LocalDate.of(2026, 12, 21)).cardInfo(now)
        assertEquals(LocalDate.of(2026, 12, 21), info.pausedUntil)
        assertEquals(LocalDateTime.parse("2026-12-21T07:00").atZone(zone), info.wake)
    }

    @Test fun cardWithoutAnyAlarmNightHasNoWake() {
        val now = LocalDateTime.parse("2026-12-17T12:00").atZone(zone)
        val cfg = base.copy(nights = DayOfWeek.entries.associateWith { NightSetting(alarmOn = false) })
        assertNull(cfg.cardInfo(now).wake)
    }

    @Test fun reminderChoicesAreOrdered() {
        assertEquals(listOf(15, 30, 45, 60, 90, 120), REMINDER_CHOICES)
    }
}
