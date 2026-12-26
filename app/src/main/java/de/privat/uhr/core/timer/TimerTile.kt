package de.privat.uhr.core.timer

/** What the Quick Settings tile says about all timers together. */
sealed interface TimerTile {
    data object Idle : TimerTile
    data object Done : TimerTile
    data class Paused(val remainingMillis: Long) : TimerTile
    data class Running(val remainingMillis: Long) : TimerTile {
        /** formatCountdown rounds up to full seconds; this is when the shown second changes. */
        val millisToNextChange: Long get() = (remainingMillis - 1) % 1000 + 1
    }
}

/** An expired timer comes first, then the running one that ends next, then the paused one with the least time left. */
fun timerTile(timers: List<TimerState>, now: Long): TimerTile {
    val nextToEnd = timers.filter { it.isRunning }.minOfOrNull { it.remaining(now) }
    val paused = timers.filter { it.isPaused }.minOfOrNull { it.remaining(now) }
    return when {
        nextToEnd != null && nextToEnd <= 0 -> TimerTile.Done
        nextToEnd != null -> TimerTile.Running(nextToEnd)
        paused != null -> TimerTile.Paused(paused)
        else -> TimerTile.Idle
    }
}
