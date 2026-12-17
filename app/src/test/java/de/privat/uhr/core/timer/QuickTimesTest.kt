package de.privat.uhr.core.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickTimesTest {
    @Test fun nothingStoredGivesDefault() = assertEquals(listOf(5, 30, 60), QuickTimes.decode(null))

    @Test fun roundTrip() {
        val m = listOf(1, 45, 120)
        assertEquals(m, QuickTimes.decode(QuickTimes.encode(m)))
    }

    @Test fun brokenSlotsFallBackToDefault() =
        assertEquals(listOf(7, 30, 60), QuickTimes.decode("7,x,1000"))

    @Test fun zeroFallsBackToDefault() = assertEquals(listOf(5, 30, 60), QuickTimes.decode("0,30,60"))

    @Test fun tooShortIsFilledWithDefault() = assertEquals(listOf(2, 30, 60), QuickTimes.decode("2"))

    @Test fun replaceChangesOneSlot() =
        assertEquals(listOf(5, 15, 60), QuickTimes.replace(QuickTimes.DEFAULT, 1, 15))

    @Test fun replaceIgnoresInvalidMinutes() {
        assertEquals(QuickTimes.DEFAULT, QuickTimes.replace(QuickTimes.DEFAULT, 1, 0))
        assertEquals(QuickTimes.DEFAULT, QuickTimes.replace(QuickTimes.DEFAULT, 1, 1000))
        assertEquals(QuickTimes.DEFAULT, QuickTimes.replace(QuickTimes.DEFAULT, 3, 10))
    }
}
