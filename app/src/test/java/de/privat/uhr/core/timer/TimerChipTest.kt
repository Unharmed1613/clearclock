package de.privat.uhr.core.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerChipTest {
    private val h3 = 3 * 60 * 60_000L
    private val t0 = 1_000_000L

    /** Fester Text würde den mitlaufenden Countdown im Statusleisten-Chip überdecken. */
    @Test fun runningTimerHasNoFixedChipText() =
        assertNull(timerChipText(startTimer(h3, t0), pausedLabel = "Pause"))

    @Test fun pausedTimerShowsPausedLabelAsChipText() =
        assertEquals("Pause", timerChipText(startTimer(h3, t0).pause(t0 + 60_000), pausedLabel = "Pause"))
}
