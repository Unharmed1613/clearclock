package de.privat.uhr.bedtime

import de.privat.uhr.bedtime.data.BedtimeDao
import de.privat.uhr.bedtime.data.BedtimeNightEntity
import de.privat.uhr.bedtime.data.BedtimeSettingsEntity
import de.privat.uhr.bedtime.data.toConfig
import de.privat.uhr.bedtime.data.toEntities
import de.privat.uhr.core.alarm.DaysOff
import de.privat.uhr.core.bedtime.BedtimeConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId

class BedtimeRepository(
    private val dao: BedtimeDao,
    /** Mornings without the wake-up alarm, for [BedtimeConfig.wakeDaysOff]. */
    private val wakeDaysOff: suspend () -> DaysOff = { DaysOff.NONE },
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val _config = MutableStateFlow<BedtimeConfig?>(null)
    /** Null until [load] has run. */
    val config: StateFlow<BedtimeConfig?> = _config

    private val lock = Mutex()

    suspend fun load(): BedtimeConfig = lock.withLock { read() }

    /** Writes the changed config and refreshes [config]. Does not sync alarm or mode. */
    suspend fun update(block: (BedtimeConfig) -> BedtimeConfig): BedtimeConfig = lock.withLock {
        val old = dao.getSettings()
        val next = block(toConfig(old, dao.getNights(), zone()).copy(wakeDaysOff = wakeDaysOff()))
        val (s, nights) = next.toEntities(old?.zenRuleId, old?.filterSetByUs ?: false)
        dao.save(s, nights)
        _config.value = next
        next
    }

    suspend fun zenRuleId(): String? = dao.getSettings()?.zenRuleId

    suspend fun setZenRuleId(id: String?) = lock.withLock {
        val (s, nights) = currentEntities()
        dao.save(s.copy(zenRuleId = id), nights)
    }

    suspend fun filterSetByUs(): Boolean = dao.getSettings()?.filterSetByUs ?: false

    suspend fun setFilterSetByUs(v: Boolean) = lock.withLock {
        val (s, nights) = currentEntities()
        dao.save(s.copy(filterSetByUs = v), nights)
    }

    private suspend fun read(): BedtimeConfig {
        val config = toConfig(dao.getSettings(), dao.getNights(), zone()).copy(wakeDaysOff = wakeDaysOff())
        _config.value = config
        return config
    }

    private suspend fun currentEntities(): Pair<BedtimeSettingsEntity, List<BedtimeNightEntity>> {
        val old = dao.getSettings()
        return toConfig(old, dao.getNights(), zone()).toEntities(old?.zenRuleId, old?.filterSetByUs ?: false)
    }
}
