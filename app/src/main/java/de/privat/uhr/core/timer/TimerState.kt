package de.privat.uhr.core.timer

/**
 * Zustand eines Timers als reine Daten. Läuft: [endAtEpochMillis] gesetzt.
 * Pausiert: [pausedRemainingMillis] gesetzt. [durationMillis] = ursprünglich gewählte Dauer,
 * [totalMillis] = Bezugsgröße für den Fortschrittsring (wächst mit +1:00).
 */
data class TimerState(
    val durationMillis: Long,
    val totalMillis: Long,
    val endAtEpochMillis: Long?,
    val pausedRemainingMillis: Long?,
) {
    val isRunning: Boolean get() = endAtEpochMillis != null
    val isPaused: Boolean get() = pausedRemainingMillis != null

    /** Restzeit; negativ = abgelaufen und im Überlauf. */
    fun remaining(now: Long): Long = endAtEpochMillis?.let { it - now } ?: pausedRemainingMillis ?: 0L

    fun isRinging(now: Long): Boolean = isRunning && remaining(now) <= 0

    /** Verbleibender Anteil 0..1 für den Ring. */
    fun progress(now: Long): Float =
        if (totalMillis <= 0) 0f else (remaining(now).toFloat() / totalMillis).coerceIn(0f, 1f)

    fun pause(now: Long): TimerState =
        if (!isRunning) this else copy(endAtEpochMillis = null, pausedRemainingMillis = remaining(now).coerceAtLeast(0))

    fun resume(now: Long): TimerState =
        if (!isPaused) this else copy(endAtEpochMillis = now + pausedRemainingMillis!!, pausedRemainingMillis = null)

    fun plusMinute(now: Long): TimerState = when {
        isRinging(now) -> copy(totalMillis = MINUTE, endAtEpochMillis = now + MINUTE)
        isRunning -> copy(totalMillis = totalMillis + MINUTE, endAtEpochMillis = endAtEpochMillis!! + MINUTE)
        else -> copy(totalMillis = totalMillis + MINUTE, pausedRemainingMillis = (pausedRemainingMillis ?: 0) + MINUTE)
    }

    fun reset(): TimerState = copy(totalMillis = durationMillis, endAtEpochMillis = null, pausedRemainingMillis = durationMillis)

    companion object {
        const val MINUTE = 60_000L
    }
}

fun startTimer(totalMillis: Long, now: Long): TimerState =
    TimerState(durationMillis = totalMillis, totalMillis = totalMillis, endAtEpochMillis = now + totalMillis, pausedRemainingMillis = null)
