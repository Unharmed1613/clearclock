package de.privat.uhr.alarm.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.privat.uhr.core.alarm.Weekdays

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val days: Int = 0,
    val label: String = "",
    val ringtoneUri: String? = null,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = DEFAULT_SNOOZE,
    val enabled: Boolean = true,
    val snoozedUntil: Long? = null,
    val lastScheduledAt: Long? = null,
) {
    val weekdays: Weekdays get() = Weekdays(days)

    companion object {
        const val DEFAULT_SNOOZE = 10
        const val MAX_SNOOZE = 60
    }
}
