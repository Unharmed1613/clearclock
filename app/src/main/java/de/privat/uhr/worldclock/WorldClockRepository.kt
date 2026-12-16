package de.privat.uhr.worldclock

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import de.privat.uhr.core.worldclock.decodeZones
import de.privat.uhr.core.worldclock.encodeZones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The cities on the world clock tab, as time zone ids in the order the user added them. */
class WorldClockRepository(private val prefs: DataStore<Preferences>) {
    val zones: Flow<List<String>> = prefs.data.map { p -> decodeZones(p[KEY]).filter { Cities.isUsable(it) } }

    suspend fun add(zoneId: String) = change { if (zoneId in it) it else it + zoneId }

    suspend fun remove(zoneId: String) = change { it - zoneId }

    /** Puts a removed city back where it was (undo). */
    suspend fun restore(zoneId: String, index: Int) = change {
        if (zoneId in it) it else it.toMutableList().apply { add(index.coerceIn(0, size), zoneId) }
    }

    private suspend fun change(block: (List<String>) -> List<String>) {
        prefs.edit { p -> p[KEY] = encodeZones(block(decodeZones(p[KEY]))) }
    }

    private companion object {
        val KEY = stringPreferencesKey("world_clock_zones")
    }
}
