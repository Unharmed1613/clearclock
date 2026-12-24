package de.privat.uhr.core.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DaysOffTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val daily = Weekdays(0b1111111)
    private val workdays = Weekdays(0b0011111)
    // 7 Dec 2026 is a Monday.
    private fun dec(d: Int, h: Int = 8, m: Int = 0) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, berlin)
    private fun day(d: Int) = LocalDate.of(2026, 12, d)
    private fun off(vararg spans: Pair<LocalDate, LocalDate>) = DaysOff(spans.map { DateSpan(it.first, it.second) })

    @Test fun spanIncludesFirstAndLastDay() {
        val o = off(day(8) to day(10))
        assertFalse(day(7) in o)
        assertTrue(day(8) in o)
        assertTrue(day(10) in o)
        assertFalse(day(11) in o)
    }

    @Test fun singleDayIsSkipped() =
        assertEquals(dec(9, 7), nextTrigger(7, 0, daily, dec(7), off(day(8) to day(8))))

    @Test fun rangeIsSkippedAndTheAlarmComesBack() =
        assertEquals(dec(14, 7), nextTrigger(7, 0, workdays, dec(7), off(day(8) to day(11))))

    @Test fun overlappingEntriesAddUp() =
        assertEquals(dec(13, 7), nextTrigger(7, 0, daily, dec(7), off(day(8) to day(10), day(9) to day(12), day(9) to day(9))))

    @Test fun rangeLongerThanAWeek() =
        assertEquals(
            ZonedDateTime.of(2027, 3, 1, 7, 0, 0, 0, berlin),
            nextTrigger(7, 0, Weekdays(1), dec(7), off(day(8) to LocalDate.of(2027, 2, 27))),
        )

    @Test fun lastDayOffOnTheOnlyWeekdayGoesOneWeekFurther() =
        assertEquals(dec(21, 7), nextTrigger(7, 0, Weekdays(1), dec(8), off(day(14) to day(14))))

    @Test fun dayOffTodayBeforeTheAlarmTime() =
        assertEquals(dec(8, 9), nextTrigger(9, 0, daily, dec(7), off(day(7) to day(7))))

    @Test fun dayOffTodayAfterTheAlarmTimeChangesNothing() {
        val o = off(day(7) to day(7))
        assertEquals(dec(8, 7), nextTrigger(7, 0, daily, dec(7), o))
        assertNull(againFrom(7, 0, daily, dec(7), o))
    }

    @Test fun oneTimeAlarmRingsOnADayOff() =
        assertEquals(dec(7, 9), nextTrigger(9, 0, Weekdays.NONE, dec(7), off(day(7) to day(9))))

    @Test fun endedEntryChangesNothing() =
        assertEquals(dec(7, 9), nextTrigger(9, 0, daily, dec(7), off(day(1) to day(6))))

    @Test fun againFromOnlyWhenTheNextRingIsDropped() {
        val o = off(day(9) to day(11))
        assertNull(againFrom(7, 0, workdays, dec(7), o))
        assertEquals(day(14), againFrom(7, 0, workdays, dec(8), o))
    }

    @Test fun firstRingAfterDaysOffAcrossDaylightSaving() {
        // Clocks go forward on 28 Mar 2027; 02:30 does not exist that night.
        val now = ZonedDateTime.of(2027, 3, 26, 8, 0, 0, 0, berlin)
        val march = { d: Int -> LocalDate.of(2027, 3, d) }
        assertEquals(ZonedDateTime.of(2027, 3, 28, 3, 30, 0, 0, berlin), nextTrigger(2, 30, daily, now, off(march(27) to march(27))))
        assertEquals(ZonedDateTime.of(2027, 3, 29, 2, 30, 0, 0, berlin), nextTrigger(2, 30, daily, now, off(march(27) to march(28))))
    }
}
