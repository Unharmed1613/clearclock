package de.privat.uhr.alarm.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.data.DaysOffEntity
import de.privat.uhr.alarm.data.DaysOffRepository
import de.privat.uhr.alarm.ring.AlarmNotifications
import de.privat.uhr.bedtime.BedtimeRepository
import de.privat.uhr.common.Graph
import de.privat.uhr.core.alarm.DaysOff
import de.privat.uhr.core.bedtime.BedtimeConfig
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmViewModel(
    private val repo: AlarmRepository = Graph.alarms,
    bedtimeRepo: BedtimeRepository = Graph.bedtime,
    private val daysOffRepo: DaysOffRepository = Graph.daysOff,
) : ViewModel() {
    val alarms: StateFlow<List<AlarmEntity>?> =
        repo.alarms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null until loaded. Ended entries are still in it for a short time. */
    val daysOff: StateFlow<List<DaysOffEntity>?> =
        daysOffRepo.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** For the bedtime card: next wake-up and pause. Null until loaded. */
    val bedtime: StateFlow<BedtimeConfig?> = bedtimeRepo.config

    init {
        viewModelScope.launch { if (bedtimeRepo.config.value == null) bedtimeRepo.load() }
    }

    fun nextTriggerMillis(a: AlarmEntity, off: DaysOff): Long? = repo.triggerFor(a, off = off)

    /** Also brings an entry back after "Undo". */
    fun saveDaysOff(e: DaysOffEntity) = viewModelScope.launch { daysOffRepo.save(e) }
    fun removeDaysOff(e: DaysOffEntity) = viewModelScope.launch { daysOffRepo.delete(e.id) }

    fun setEnabled(id: Long, enabled: Boolean) = viewModelScope.launch {
        repo.setEnabled(id, enabled)
        clearSnoozeNotice(id)
        // The bedtime card's switch also decides the sunrise before it.
        if (repo.get(id)?.kind == AlarmEntity.KIND_BEDTIME) Graph.bedtimeEngine.sync()
    }

    /** Speichert und liefert den geplanten Zeitpunkt zurück (für die Snackbar). */
    fun save(a: AlarmEntity, onSaved: (Long) -> Unit) = viewModelScope.launch {
        val id = repo.upsert(a.copy(enabled = true, snoozedUntil = null))
        clearSnoozeNotice(id)
        repo.get(id)?.lastScheduledAt?.let(onSaved)
    }

    fun delete(a: AlarmEntity) = viewModelScope.launch {
        repo.delete(a.id)
        clearSnoozeNotice(a.id)
    }

    /** Ein laufendes Schlummern endet durch Ausschalten/Speichern/Löschen – die Benachrichtigung auch. */
    private fun clearSnoozeNotice(id: Long) = AlarmNotifications.cancelSnoozed(Graph.app, id)

    fun restore(a: AlarmEntity) = viewModelScope.launch { repo.upsert(a) }
}
