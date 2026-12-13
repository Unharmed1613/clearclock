package de.privat.uhr.core.timer

/**
 * Fester Text für den Statusleisten-Chip (Live Update, ab Android 16). Nur beim pausierten Timer
 * ([pausedLabel], z. B. „Pause“): Ein laufender Timer bekommt keinen, sonst überdeckt der einmal
 * gesetzte Text den mitlaufenden Countdown und der Chip bleibt beim Startwert stehen.
 */
fun timerChipText(s: TimerState, pausedLabel: String): String? =
    if (s.isPaused) pausedLabel else null
