package de.privat.uhr.core.format

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test fun stopwatchShort() = assertEquals("00:03.17", formatStopwatch(3_170))
    @Test fun stopwatchHours() = assertEquals("1:02:03.45", formatStopwatch(3_723_450))
    @Test fun countdownMinutes() = assertEquals("29:59", formatCountdown(1_799_000))
    @Test fun countdownRoundsUpPartialSecond() = assertEquals("0:01", formatCountdown(1))
    @Test fun countdownHours() = assertEquals("1:00:00", formatCountdown(3_600_000))
    @Test fun countdownNegative() = assertEquals("−0:05", formatCountdown(-5_000))
}
