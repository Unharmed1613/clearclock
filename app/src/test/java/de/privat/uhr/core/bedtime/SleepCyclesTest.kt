package de.privat.uhr.core.bedtime

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class SleepCyclesTest {
    private fun t(h: Int, m: Int) = LocalTime.of(h, m)

    @Test fun bedtimesForSeven() =
        assertEquals(listOf(t(21, 45), t(23, 15), t(0, 45)), bedtimesFor(t(7, 0)))

    @Test fun bedtimesAcrossMidnight() =
        assertEquals(listOf(t(15, 45), t(17, 15), t(18, 45)), bedtimesFor(t(1, 0)))

    @Test fun wakeTimesFromNow() =
        assertEquals(listOf(t(5, 45), t(7, 15), t(8, 45)), wakeTimesFrom(t(23, 30)))

    @Test fun cyclesShownMatchTheTimes() =
        assertEquals(listOf(6, 5, 4), BEDTIME_CYCLES)
}
