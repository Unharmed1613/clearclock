package de.privat.uhr.core.timer

/** Timer-Eingabe: Ziffern füllen sich von rechts in HHMMSS, max. 6 Ziffern. */
data class TimerDigits(val digits: String = "") {
    private val padded get() = digits.padStart(6, '0')
    val hours: Int get() = padded.substring(0, 2).toInt()
    val minutes: Int get() = padded.substring(2, 4).toInt()
    val seconds: Int get() = padded.substring(4, 6).toInt()
    val isEmpty: Boolean get() = digits.isEmpty()

    fun push(c: Char): TimerDigits {
        require(c.isDigit())
        if (digits.length >= 6 || (digits.isEmpty() && c == '0')) return this
        return copy(digits = digits + c)
    }

    fun pushDoubleZero(): TimerDigits = push('0').push('0')
    fun backspace(): TimerDigits = copy(digits = digits.dropLast(1))

    /** Werte > 59 werden normalisiert („90“ Sekunden = 90 s). */
    fun totalSeconds(): Long = hours * 3600L + minutes * 60L + seconds
}
