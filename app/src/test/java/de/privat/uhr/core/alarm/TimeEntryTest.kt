package de.privat.uhr.core.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class TimeEntryTest {
    private fun entry(vararg d: Int) = TimeEntry().apply { d.forEach { push(it) } }

    @Test fun digitsFillFromRight() {
        val e = entry(6, 4, 7)
        assertEquals("06:47", e.display)
        assertEquals(LocalTime.of(6, 47), e.toTime())
    }
    @Test fun emptyShowsZeros() = assertEquals("00:00", TimeEntry().display)
    @Test fun invalidHourIsNull() = assertNull(entry(2, 5, 0, 0).toTime())
    @Test fun invalidMinuteIsNull() = assertNull(entry(9, 7, 5).toTime())
    @Test fun maxFourDigits() = assertEquals("12:34", entry(1, 2, 3, 4, 5).display)
    @Test fun backspaceRemovesLast() {
        val e = entry(1, 2, 3)
        e.backspace()
        assertEquals("00:12", e.display)
    }

    @Test fun completeOnlyWithFourDigitsAndValidTime() {
        val e = TimeEntry()
        listOf(1, 0, 0).forEach(e::push)
        assertFalse(e.isComplete)
        e.push(5)
        assertTrue(e.isComplete)
        assertFalse(TimeEntry("2560").isComplete)
    }
}
