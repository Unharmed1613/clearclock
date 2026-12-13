package de.privat.uhr.alarm.ring

/** Was gerade klingelt – für Klingelbildschirm und Benachrichtigung. */
data class RingInfo(
    val kind: Kind,
    val alarmId: Long,
    val title: String,
    val timeText: String,
    val snoozeMinutes: Int,
    /** Klingelnde Timer (bei [Kind.TIMER]); laufen mehrere gleichzeitig ab, klingeln sie gemeinsam. */
    val timerIds: List<Long> = emptyList(),
) {
    enum class Kind { ALARM, TIMER }
}
