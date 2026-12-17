package de.privat.uhr.timer

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import de.privat.uhr.common.Graph
import de.privat.uhr.core.timer.QuickTimes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The user's minutes for the three quick-start buttons on the timer screen. */
object TimerQuickTimes {
    private val KEY = stringPreferencesKey("timer_quick_minutes")

    val minutes: Flow<List<Int>> get() = Graph.prefs.data.map { QuickTimes.decode(it[KEY]) }

    suspend fun set(slot: Int, minutes: Int) {
        Graph.prefs.edit { it[KEY] = QuickTimes.encode(QuickTimes.replace(QuickTimes.decode(it[KEY]), slot, minutes)) }
    }
}
