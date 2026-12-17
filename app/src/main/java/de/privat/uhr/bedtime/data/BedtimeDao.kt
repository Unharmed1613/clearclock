package de.privat.uhr.bedtime.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BedtimeDao {
    @Query("SELECT * FROM bedtime_settings WHERE id = 1")
    fun observe(): Flow<BedtimeSettingsEntity?>

    @Query("SELECT * FROM bedtime_settings WHERE id = 1")
    suspend fun getSettings(): BedtimeSettingsEntity?

    @Query("SELECT * FROM bedtime_nights ORDER BY dayOfWeek")
    suspend fun getNights(): List<BedtimeNightEntity>

    @Upsert
    suspend fun upsertSettings(settings: BedtimeSettingsEntity)

    @Upsert
    suspend fun upsertNights(nights: List<BedtimeNightEntity>)

    @Transaction
    suspend fun save(settings: BedtimeSettingsEntity, nights: List<BedtimeNightEntity>) {
        upsertSettings(settings)
        upsertNights(nights)
    }
}
