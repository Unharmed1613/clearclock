package de.privat.uhr.core.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateTest {
    private val min30 = 30 * 60_000L
    private val t0 = 1_000_000L

    @Test fun runningCountsDown() {
        val s = startTimer(min30, t0)
        assertEquals(min30 - 1000, s.remaining(t0 + 1000))
        assertTrue(s.isRunning)
    }
    @Test fun pauseAndResumeKeepRemaining() {
        val p = startTimer(min30, t0).pause(t0 + 5000)
        assertTrue(p.isPaused); assertFalse(p.isRunning)
        assertEquals(min30 - 5000, p.remaining(t0 + 99_999))
        val r = p.resume(t0 + 100_000)
        assertEquals(min30 - 5000, r.remaining(t0 + 100_000))
    }
    @Test fun plusMinuteWhileRunning() =
        assertEquals(min30 + 60_000 - 1000, startTimer(min30, t0).plusMinute(t0 + 1000).remaining(t0 + 1000))
    @Test fun plusMinuteWhilePaused() =
        assertEquals(min30 + 60_000, startTimer(min30, t0).pause(t0).plusMinute(t0).remaining(t0))
    @Test fun ringingWhenRemainingNotPositive() {
        val s = startTimer(60_000, t0)
        assertFalse(s.isRinging(t0 + 59_999))
        assertTrue(s.isRinging(t0 + 60_000))
        assertEquals(-5000, s.remaining(t0 + 65_000))
    }
    @Test fun plusMinuteDuringOverflowRestartsCountdown() {
        val s = startTimer(60_000, t0).plusMinute(t0 + 65_000)
        assertEquals(60_000, s.remaining(t0 + 65_000))
        assertTrue(s.isRunning)
        assertFalse(s.isRinging(t0 + 65_000))
    }
    @Test fun resetGoesToPausedFullOriginalDuration() {
        val s = startTimer(min30, t0).plusMinute(t0).reset()
        assertTrue(s.isPaused)
        assertEquals(min30, s.remaining(t0 + 50_000))
        assertEquals(min30, s.totalMillis)
    }
    @Test fun progressFraction() =
        assertEquals(0.5f, startTimer(60_000, t0).progress(t0 + 30_000), 0.0001f)
}
