package de.privat.uhr.worldclock.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.privat.uhr.common.Graph
import de.privat.uhr.worldclock.Cities
import de.privat.uhr.worldclock.City
import de.privat.uhr.worldclock.WorldClockRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class WorldClockViewModel(private val repo: WorldClockRepository = Graph.worldClock) : ViewModel() {
    val zones: StateFlow<List<String>?> = repo.zones.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _cities = MutableStateFlow<List<City>?>(null)

    /** All cities to pick from; read from the time zone data the first time the picker opens. */
    val cities: StateFlow<List<City>?> = _cities.asStateFlow()
    private var citiesLocale: Locale? = null

    fun loadCities() {
        val locale = Locale.getDefault()
        if (citiesLocale == locale) return
        citiesLocale = locale
        viewModelScope.launch { _cities.value = withContext(Dispatchers.Default) { Cities.all(locale) } }
    }

    fun add(zoneId: String) = viewModelScope.launch { repo.add(zoneId) }

    fun remove(zoneId: String) = viewModelScope.launch { repo.remove(zoneId) }

    fun restore(zoneId: String, index: Int) = viewModelScope.launch { repo.restore(zoneId, index) }
}
