package de.privat.uhr.alarm.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.privat.uhr.core.alarm.DateSpan
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** A single day off (first = last) or a range; both days are included. */
@Entity(tableName = "days_off")
data class DaysOffEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val firstEpochDay: Long,
    val lastEpochDay: Long,
) {
    val span: DateSpan get() = DateSpan(LocalDate.ofEpochDay(firstEpochDay), LocalDate.ofEpochDay(lastEpochDay))
}

@Dao
interface DaysOffDao {
    @Query("SELECT * FROM days_off ORDER BY firstEpochDay, lastEpochDay")
    fun observeAll(): Flow<List<DaysOffEntity>>

    @Query("SELECT * FROM days_off")
    suspend fun getAll(): List<DaysOffEntity>

    @Upsert
    suspend fun upsert(entry: DaysOffEntity)

    @Query("DELETE FROM days_off WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM days_off WHERE lastEpochDay < :beforeEpochDay")
    suspend fun deleteEndedBefore(beforeEpochDay: Long)
}
