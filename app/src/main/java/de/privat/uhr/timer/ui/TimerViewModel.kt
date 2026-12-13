package de.privat.uhr.timer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.privat.uhr.common.Graph
import de.privat.uhr.core.timer.TimerDigits
import de.privat.uhr.timer.TimerRepository
import de.privat.uhr.timer.data.TimerEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TimerViewModel(private val repo: TimerRepository = Graph.timer) : ViewModel() {
    /** null = noch nicht geladen. */
    val timers: StateFlow<List<TimerEntity>?> = repo.timers.map { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _digits = MutableStateFlow(TimerDigits())
    val digits: StateFlow<TimerDigits> = _digits.asStateFlow()

    /** Name für den nächsten neuen Timer (leer = keiner). */
    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    /** true = Eingabe für einen weiteren Timer offen, obwohl schon welche laufen. */
    private val _adding = MutableStateFlow(false)
    val adding: StateFlow<Boolean> = _adding.asStateFlow()

    fun type(c: Char) { _digits.value = _digits.value.push(c) }
    fun typeDoubleZero() { _digits.value = _digits.value.pushDoubleZero() }
    fun backspace() { _digits.value = _digits.value.backspace() }
    fun setName(n: String) { _name.value = n.take(40) }
    fun startAdding() { _adding.value = true }
    fun cancelAdding() { _adding.value = false; _digits.value = TimerDigits(); _name.value = "" }

    fun startTyped() {
        val ms = _digits.value.totalSeconds() * 1000
        if (ms > 0) start(ms)
    }

    fun startQuick(minutes: Int) = start(minutes * 60_000L)

    private fun start(ms: Long) {
        val label = _name.value
        cancelAdding()
        viewModelScope.launch { repo.add(ms, label) }
    }

    fun togglePause(t: TimerEntity) = viewModelScope.launch { if (t.state.isRunning) repo.pause(t.id) else repo.resume(t.id) }
    fun plusMinute(id: Long) = viewModelScope.launch { repo.plusMinute(id) }
    fun reset(id: Long) = viewModelScope.launch { repo.reset(id) }
    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }
    fun rename(id: Long, label: String) = viewModelScope.launch { repo.rename(id, label) }
}
