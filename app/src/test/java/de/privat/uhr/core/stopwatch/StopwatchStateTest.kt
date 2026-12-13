package de.privat.uhr.core.stopwatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StopwatchStateTest {
    @Test fun elapsedSumsAcrossPause() {
        var s = StopwatchState.IDLE.start(1000)
        s = s.pause(4000)              // 3 s
        assertEquals(3000, s.elapsed(99_999))
        s = s.start(10_000)
        assertEquals(5000, s.elapsed(12_000))
        assertTrue(s.isRunning)
    }
    @Test fun lapsFastestSlowest() {
        var s = StopwatchState.IDLE.start(0)
        s = s.lap(10_000).lap(25_000).lap(32_000)
        assertEquals(listOf(10_000L, 15_000L, 7_000L), s.lapDurations())
        assertEquals(2, s.fastestLapIndex())
        assertEquals(1, s.slowestLapIndex())
    }
    @Test fun fastestNullWithOneLap() = assertNull(StopwatchState.IDLE.start(0).lap(5).fastestLapIndex())
    @Test fun resetClears() = assertEquals(StopwatchState.IDLE, StopwatchState.IDLE.start(0).lap(5).pause(9).reset())

    private val running = StopwatchState.IDLE.start(1000).lap(3000)

    @Test fun bootBroadcastWithoutRebootKeepsState() =
        assertEquals(running, running.afterBootBroadcast(savedBootCount = 7, bootCount = 7))
    @Test fun rebootResets() =
        assertEquals(StopwatchState.IDLE, running.afterBootBroadcast(savedBootCount = 7, bootCount = 8))
    @Test fun unknownBootCountResets() {
        assertEquals(StopwatchState.IDLE, running.afterBootBroadcast(savedBootCount = null, bootCount = 8))
        assertEquals(StopwatchState.IDLE, running.afterBootBroadcast(savedBootCount = null, bootCount = null))
    }

    @Test fun openingTheAppKeepsTheStopwatchWithinOneBoot() =
        assertEquals(running, running.afterAppOpened(savedBootCount = 7, bootCount = 7))
    @Test fun openingTheAppResetsAStopwatchFromAnotherBootOrPhone() =
        assertEquals(StopwatchState.IDLE, running.afterAppOpened(savedBootCount = 7, bootCount = 8))
    @Test fun openingTheAppKeepsTheStopwatchIfTheBootCountIsUnknown() {
        assertEquals(running, running.afterAppOpened(savedBootCount = null, bootCount = 8))
        assertEquals(running, running.afterAppOpened(savedBootCount = 7, bootCount = null))
    }
}
