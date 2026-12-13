package de.privat.uhr.core.alarm

import java.time.LocalTime

/** Uhrzeit-Eintippen: Ziffern füllen sich von rechts (6,4,7 → 06:47), max. 4 Ziffern. */
class TimeEntry(initial: String = "") {
    var digits: String = initial.filter(Char::isDigit).takeLast(4)
        private set

    fun push(digit: Int) {
        require(digit in 0..9)
        if (digits.length < 4) digits += digit
    }

    fun backspace() {
        digits = digits.dropLast(1)
    }

    val display: String
        get() = digits.padStart(4, '0').let { "${it.substring(0, 2)}:${it.substring(2)}" }

    /** Vier Ziffern und eine gültige Uhrzeit → Eingabe kann sich selbst schließen. */
    val isComplete: Boolean
        get() = digits.length == 4 && toTime() != null

    fun toTime(): LocalTime? {
        val p = digits.padStart(4, '0')
        val h = p.substring(0, 2).toInt()
        val m = p.substring(2).toInt()
        return if (h in 0..23 && m in 0..59) LocalTime.of(h, m) else null
    }
}
