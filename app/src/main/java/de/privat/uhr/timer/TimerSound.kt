package de.privat.uhr.timer

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import de.privat.uhr.common.Graph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Ein gemeinsamer Ton für alle Timer (null = System-Standard-Weckton). */
object TimerSound {
    private val KEY = stringPreferencesKey("timer_ringtone")

    val uri: Flow<String?> get() = Graph.prefs.data.map { it[KEY] }

    suspend fun get(): String? = uri.first()

    suspend fun set(value: String?) {
        Graph.prefs.edit { if (value == null) it.remove(KEY) else it[KEY] = value }
    }
}
