package de.privat.uhr.core.alarm

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class NextAlarmTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    // 2026-12-07 ist ein Montag
    private fun mon(h: Int, m: Int, s: Int = 0) = ZonedDateTime.of(2026, 12, 7, h, m, s, 0, berlin)

    @Test fun oneShotLaterToday() =
        assertEquals(mon(9, 0), nextTrigger(9, 0, Weekdays.NONE, mon(8, 0)))

    @Test fun oneShotSameMinuteWithSecondsGoesToTomorrow() =
        assertEquals(mon(9, 0).plusDays(1), nextTrigger(9, 0, Weekdays.NONE, mon(9, 0, 30)))

    @Test fun oneShotExactlyNowGoesToTomorrow() =
        assertEquals(mon(9, 0).plusDays(1), nextTrigger(9, 0, Weekdays.NONE, mon(9, 0)))

    @Test fun repeatingPicksNextSelectedDay() {
        val days = Weekdays.NONE.toggle(DayOfWeek.MONDAY).toggle(DayOfWeek.WEDNESDAY)
        assertEquals(mon(9, 0).plusDays(2), nextTrigger(9, 0, days, mon(10, 0)))
    }

    @Test fun repeatingSundayOnlyOnSundayAfterTimeGoesToNextWeek() {
        val sun = ZonedDateTime.of(2026, 12, 13, 10, 0, 0, 0, berlin)
        val days = Weekdays.NONE.toggle(DayOfWeek.SUNDAY)
        assertEquals(sun.withHour(9).plusWeeks(1), nextTrigger(9, 0, days, sun))
    }

    @Test fun springForwardGapMovesToValidTime() {
        val now = ZonedDateTime.of(2027, 3, 28, 1, 0, 0, 0, berlin)
        val t = nextTrigger(2, 30, Weekdays.NONE, now)
        assertEquals(ZonedDateTime.of(2027, 3, 28, 3, 30, 0, 0, berlin), t)
        assertEquals(2 * 3600, t.offset.totalSeconds)
    }

    @Test fun fallBackOverlapRingsOnceAtEarlierOffset() {
        val now = ZonedDateTime.of(2027, 10, 31, 1, 0, 0, 0, berlin)
        val t = nextTrigger(2, 30, Weekdays.NONE, now)
        assertEquals(2 * 3600, t.offset.totalSeconds)
        // Nach der ersten 02:30 ist die nächste erst am Folgetag
        val after = nextTrigger(2, 30, Weekdays.NONE, t.plusMinutes(1).withLaterOffsetAtOverlap())
        assertEquals(1, after.dayOfMonth)
    }

    @Test fun durationUntilFormatsGap() =
        assertEquals(java.time.Duration.ofMinutes(492), durationUntil(mon(17, 0), mon(8, 48)))
}
