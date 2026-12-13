package de.privat.uhr.stopwatch.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.privat.uhr.common.Graph
import de.privat.uhr.core.stopwatch.StopwatchState
import de.privat.uhr.stopwatch.StopwatchRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StopwatchViewModel(private val repo: StopwatchRepository = Graph.stopwatch) : ViewModel() {
    val state: StateFlow<StopwatchState?> = repo.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun start() = viewModelScope.launch { repo.start() }
    fun pause() = viewModelScope.launch { repo.pause() }
    fun lap() = viewModelScope.launch { repo.lap() }
    fun reset() = viewModelScope.launch { repo.reset() }
}
