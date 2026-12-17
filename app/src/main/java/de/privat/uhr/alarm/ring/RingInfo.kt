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
    /** The instant that is ringing now (bedtime alarms: wake or snooze time); null for timers and placeholders. */
    val dueAtMillis: Long? = null,
    /** After dismissing on the ring screen, ask "How do you feel right now?" (bedtime alarm, question on). */
    val askMood: Boolean = false,
) {
    enum class Kind { ALARM, TIMER }
}
