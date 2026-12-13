package de.privat.uhr.core.stopwatch

/**
 * Stoppuhr als reine Daten auf Basis von elapsedRealtime.
 * [laps] enthält die kumulierten Gesamtzeiten beim Drücken von „Runde“.
 */
data class StopwatchState(
    val startedAtElapsed: Long?,
    val accumulatedMillis: Long,
    val laps: List<Long>,
) {
    val isRunning: Boolean get() = startedAtElapsed != null
    val isIdle: Boolean get() = this == IDLE

    fun elapsed(nowElapsed: Long): Long = accumulatedMillis + (startedAtElapsed?.let { nowElapsed - it } ?: 0L)

    fun start(nowElapsed: Long) = if (isRunning) this else copy(startedAtElapsed = nowElapsed)
    fun pause(nowElapsed: Long) = if (!isRunning) this else copy(startedAtElapsed = null, accumulatedMillis = elapsed(nowElapsed))
    fun lap(nowElapsed: Long) = if (!isRunning) this else copy(laps = laps + elapsed(nowElapsed))
    fun reset() = IDLE

    /**
     * Handles a boot broadcast. elapsedRealtime restarts with the device, so the state is only valid within one boot.
     * Android also sends boot broadcasts when a force-stopped app is opened again; the boot count tells them apart.
     */
    fun afterBootBroadcast(savedBootCount: Int?, bootCount: Int?) =
        if (bootCount != null && savedBootCount == bootCount) this else IDLE

    /** The app came to the front: reset only a state that is known to be from another boot, or from another phone (backup). */
    fun afterAppOpened(savedBootCount: Int?, bootCount: Int?) =
        if (savedBootCount != null && bootCount != null && savedBootCount != bootCount) IDLE else this

    fun lapDurations(): List<Long> = laps.mapIndexed { i, total -> total - (laps.getOrNull(i - 1) ?: 0L) }

    fun fastestLapIndex(): Int? = lapDurations().takeIf { it.size >= 2 }?.let { d -> d.indices.minBy { d[it] } }
    fun slowestLapIndex(): Int? = lapDurations().takeIf { it.size >= 2 }?.let { d -> d.indices.maxBy { d[it] } }

    companion object {
        val IDLE = StopwatchState(null, 0L, emptyList())
    }
}
