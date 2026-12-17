package de.privat.uhr.bedtime

import de.privat.uhr.bedtime.data.BedtimeDao
import de.privat.uhr.bedtime.data.BedtimeNightEntity
import de.privat.uhr.bedtime.data.BedtimeSettingsEntity
import de.privat.uhr.core.bedtime.DisplayEffects
import kotlinx.coroutines.flow.Flow
import java.time.ZonedDateTime

class FakeBedtimeDao : BedtimeDao {
    var settings: BedtimeSettingsEntity? = null
    var nights: Map<Int, BedtimeNightEntity> = emptyMap()
    override fun observe(): Flow<BedtimeSettingsEntity?> = error("unused")
    override suspend fun getSettings() = settings
    override suspend fun getNights() = nights.values.sortedBy { it.dayOfWeek }
    override suspend fun upsertSettings(settings: BedtimeSettingsEntity) { this.settings = settings }
    override suspend fun upsertNights(nights: List<BedtimeNightEntity>) {
        this.nights = this.nights + nights.associateBy { it.dayOfWeek }
    }
}

/** Records every call in order. */
class FakeDnd(var access: Boolean = true) : BedtimeDnd {
    val calls = mutableListOf<String>()
    override fun hasAccess() = access
    override suspend fun setActive(active: Boolean, effects: DisplayEffects) { calls += "setActive($active)" }
    override suspend fun remove() { calls += "remove" }
}

class FakeEvents : BedtimeEventScheduler {
    val at = mutableMapOf<BedtimeEvent, ZonedDateTime?>()
    override fun set(event: BedtimeEvent, at: ZonedDateTime?) { this.at[event] = at }
}
