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
    /** Makes the next setActive(true) throw, like a failing system call. */
    var failNextActivation = false
    override fun hasAccess() = access
    /** What the system reports for the mode right now. */
    var systemOn = false
    override suspend fun isOn() = systemOn
    /** Effects of the last setActive call. */
    var lastEffects: DisplayEffects? = null
    override suspend fun setActive(active: Boolean, effects: DisplayEffects) {
        lastEffects = effects
        if (active && failNextActivation) {
            failNextActivation = false
            throw IllegalArgumentException("rule limit reached")
        }
        calls += "setActive($active)"
    }
    override suspend fun remove() { calls += "remove" }
}

class FakeEvents : BedtimeEventScheduler {
    val at = mutableMapOf<BedtimeEvent, ZonedDateTime?>()
    override fun set(event: BedtimeEvent, at: ZonedDateTime?) { this.at[event] = at }
    /** Reminder stage the pending start carries, if any. */
    var startReminder: Int? = null
    override fun setStart(at: ZonedDateTime?, reminderStage: Int?) {
        this.at[BedtimeEvent.START] = at
        startReminder = reminderStage
    }
}
