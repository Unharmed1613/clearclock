package de.privat.uhr.alarm.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.ring.AlarmNotifications
import de.privat.uhr.common.Graph
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmViewModel(private val repo: AlarmRepository = Graph.alarms) : ViewModel() {
    val alarms: StateFlow<List<AlarmEntity>?> =
        repo.alarms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun nextTriggerMillis(a: AlarmEntity): Long? = repo.triggerFor(a)

    fun setEnabled(id: Long, enabled: Boolean) = viewModelScope.launch {
        repo.setEnabled(id, enabled)
        clearSnoozeNotice(id)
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
