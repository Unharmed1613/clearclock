package de.privat.uhr.bedtime.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** One answer to "How do you feel right now?" per morning; [epochDay] is the local date of the answer. */
@Entity(tableName = "mood_entries")
data class MoodEntity(
    @PrimaryKey val epochDay: Long,
    /** 1 (very bad) to 5 (very good). */
    val value: Int,
    val atMillis: Long,
)

@Dao
interface MoodDao {
    @Upsert
    suspend fun upsert(e: MoodEntity)

    @Query("SELECT * FROM mood_entries WHERE epochDay >= :fromDay ORDER BY epochDay")
    fun observeFrom(fromDay: Long): Flow<List<MoodEntity>>

    @Query("DELETE FROM mood_entries WHERE epochDay < :beforeDay")
    suspend fun deleteBefore(beforeDay: Long)

    @Query("DELETE FROM mood_entries")
    suspend fun deleteAll()
}
