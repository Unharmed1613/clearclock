package de.privat.uhr.core.timer

/** Minutes of the three quick-start buttons above the timer keypad, user-editable. */
object QuickTimes {
    val DEFAULT = listOf(5, 30, 60)
    const val MAX_MINUTES = 999

    /** Stored as "5,30,60"; anything broken falls back to the default for that slot. */
    fun decode(stored: String?): List<Int> {
        val parts = stored?.split(',').orEmpty()
        return DEFAULT.indices.map { i ->
            parts.getOrNull(i)?.trim()?.toIntOrNull()?.takeIf { it in 1..MAX_MINUTES } ?: DEFAULT[i]
        }
    }

    fun encode(minutes: List<Int>): String = minutes.joinToString(",")

    fun replace(current: List<Int>, slot: Int, minutes: Int): List<Int> =
        if (slot !in current.indices || minutes !in 1..MAX_MINUTES) current
        else current.toMutableList().also { it[slot] = minutes }
}
