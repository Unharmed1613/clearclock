package de.privat.uhr.timer.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.privat.uhr.core.timer.TimerState

/** Ein Timer; mehrere können gleichzeitig laufen. [label] leer = „Timer: 10 Min.“ */
@Entity(tableName = "timers")
data class TimerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String = "",
    val durationMillis: Long,
    val totalMillis: Long,
    val endAtEpochMillis: Long?,
    val pausedRemainingMillis: Long?,
    val createdAt: Long,
) {
    val state: TimerState get() = TimerState(durationMillis, totalMillis, endAtEpochMillis, pausedRemainingMillis)

    fun with(s: TimerState) = copy(
        durationMillis = s.durationMillis,
        totalMillis = s.totalMillis,
        endAtEpochMillis = s.endAtEpochMillis,
        pausedRemainingMillis = s.pausedRemainingMillis,
    )
}
