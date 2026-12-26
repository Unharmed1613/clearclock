package de.privat.uhr.core.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerTileTest {
    private val t0 = 1_000_000L
    private fun running(ms: Long) = startTimer(ms, t0)
    private fun paused(ms: Long) = running(ms).pause(t0)

    @Test fun withoutTimersTheTileIsIdle() =
        assertEquals(TimerTile.Idle, timerTile(emptyList(), t0))

    @Test fun ofSeveralRunningTimersTheNextToEndIsShown() =
        assertEquals(TimerTile.Running(60_000), timerTile(listOf(running(300_000), running(60_000)), t0))

    @Test fun aRunningTimerGoesBeforeAShorterPausedOne() =
        assertEquals(TimerTile.Running(300_000), timerTile(listOf(paused(10_000), running(300_000)), t0))

    @Test fun ofOnlyPausedTimersTheShortestIsShown() =
        assertEquals(TimerTile.Paused(10_000), timerTile(listOf(paused(60_000), paused(10_000)), t0))

    @Test fun anExpiredTimerGoesBeforeARunningOne() =
        assertEquals(TimerTile.Done, timerTile(listOf(running(300_000), running(60_000)), t0 + 60_000))

    /** The countdown rounds up, so 59.5 s shows 1:00 and changes to 0:59 in 500 ms. */
    @Test fun theTileRedrawsWhenTheShownSecondChanges() {
        assertEquals(500L, TimerTile.Running(59_500).millisToNextChange)
        assertEquals(1_000L, TimerTile.Running(60_000).millisToNextChange)
        assertEquals(1L, TimerTile.Running(1).millisToNextChange)
    }
}
