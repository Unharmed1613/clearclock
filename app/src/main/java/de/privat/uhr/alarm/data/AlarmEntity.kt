package de.privat.uhr.alarm.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import de.privat.uhr.core.alarm.Weekdays
import java.time.LocalDate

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
    @ColumnInfo(defaultValue = "0") val kind: Int = KIND_NORMAL,
    /** Chosen date of a one-time alarm, null = next occurrence of its time; this and the next field: database version 6. */
    val dateEpochDay: Long? = null,
    /** A repeating alarm (or the bedtime alarm) that also rings on days off. */
    @ColumnInfo(defaultValue = "0") val ringOnDaysOff: Boolean = false,
) {
    val weekdays: Weekdays get() = Weekdays(days)
    /** Weekdays win: a repeating alarm has no date. */
    val date: LocalDate? get() = dateEpochDay?.takeIf { days == 0 && kind == KIND_NORMAL }?.let(LocalDate::ofEpochDay)

    companion object {
        const val DEFAULT_SNOOZE = 10
        const val MAX_SNOOZE = 60
        const val KIND_NORMAL = 0
        const val KIND_BEDTIME = 1
    }
}
