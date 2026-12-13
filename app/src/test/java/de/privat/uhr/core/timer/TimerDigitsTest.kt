package de.privat.uhr.core.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerDigitsTest {
    private fun of(s: String) = s.fold(TimerDigits()) { acc, c -> acc.push(c) }

    @Test fun oneThreeZeroIsNinetySeconds() {
        val d = of("130")
        assertEquals(0, d.hours); assertEquals(1, d.minutes); assertEquals(30, d.seconds)
        assertEquals(90L, d.totalSeconds())
    }
    @Test fun ninetySecondsNormalizes() = assertEquals(90L, of("90").totalSeconds())
    @Test fun doubleZeroAfterFive() {
        val d = of("5").pushDoubleZero()
        assertEquals(5, d.minutes); assertEquals(0, d.seconds)
    }
    @Test fun seventhDigitIgnored() = assertEquals("123456", of("1234567").digits)
    @Test fun leadingZeroIgnored() = assertEquals("", of("0").digits)
    @Test fun backspace() = assertEquals("12", of("123").backspace().digits)
    @Test fun hoursFromSixDigits() = assertEquals(12, of("123456").hours)
}
