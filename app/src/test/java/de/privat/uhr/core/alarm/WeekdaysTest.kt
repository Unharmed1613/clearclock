package de.privat.uhr.core.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class WeekdaysTest {
    @Test fun mondayIsBitZero() = assertEquals(1, Weekdays.NONE.toggle(DayOfWeek.MONDAY).mask)
    @Test fun sundayIsBitSix() = assertEquals(64, Weekdays.NONE.toggle(DayOfWeek.SUNDAY).mask)
    @Test fun toggleTwiceClears() = assertTrue(Weekdays.NONE.toggle(DayOfWeek.FRIDAY).toggle(DayOfWeek.FRIDAY).isEmpty)
    @Test fun contains() {
        val w = Weekdays.NONE.toggle(DayOfWeek.TUESDAY)
        assertTrue(DayOfWeek.TUESDAY in w)
        assertFalse(DayOfWeek.MONDAY in w)
    }
}
