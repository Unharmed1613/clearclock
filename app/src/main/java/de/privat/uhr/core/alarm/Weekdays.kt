package de.privat.uhr.core.alarm

import java.time.DayOfWeek

/** Wochentage als Bitmaske: Bit 0 = Montag … Bit 6 = Sonntag. Leer = einmaliger Wecker. */
@JvmInline
value class Weekdays(val mask: Int) {
    val isEmpty: Boolean get() = mask == 0
    operator fun contains(day: DayOfWeek): Boolean = mask and bit(day) != 0
    fun toggle(day: DayOfWeek): Weekdays = Weekdays(mask xor bit(day))

    companion object {
        val NONE = Weekdays(0)
        private fun bit(day: DayOfWeek) = 1 shl (day.value - 1)
    }
}
