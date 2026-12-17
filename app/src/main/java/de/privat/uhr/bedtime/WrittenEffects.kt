package de.privat.uhr.bedtime

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import de.privat.uhr.core.bedtime.DisplayEffects
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** The display effects last written to the zen rule successfully; kept across restarts. */
interface WrittenEffectsStore {
    suspend fun get(): DisplayEffects?
    suspend fun set(effects: DisplayEffects?)
}

/**
 * Writes our config's effects to the rule only when they differ from what was last written successfully
 * (nothing persisted counts as different). Never compares with the system's copy, which keeps the user's own
 * edits. A failed write leaves the persisted value as it was, so the next activation tries again.
 */
class EffectsWriter(private val store: WrittenEffectsStore) {
    /** Returns false when [write] failed. */
    suspend fun apply(effects: DisplayEffects, write: () -> Unit): Boolean {
        if (store.get() == effects) return true
        try {
            write()
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w(TAG, "updating the zen rule's effects failed", e)
            return false
        }
        store.set(effects)
        return true
    }

    private companion object {
        const val TAG = "EffectsWriter"
    }
}

/** In the app's DataStore, not in Room, so the database schema stays as it is. */
class DataStoreWrittenEffects(private val prefs: DataStore<Preferences>) : WrittenEffectsStore {
    private val key = stringPreferencesKey("bedtime_written_effects")

    override suspend fun get(): DisplayEffects? = prefs.data.first()[key]?.let(::decodeEffects)

    override suspend fun set(effects: DisplayEffects?) {
        prefs.edit { if (effects == null) it.remove(key) else it[key] = encodeEffects(effects) }
    }
}

/** Four characters 0/1: grayscale, dim wallpaper, dark theme, always-on display off. */
fun encodeEffects(e: DisplayEffects): String =
    listOf(e.grayscale, e.dimWallpaper, e.darkTheme, e.aodOff).joinToString("") { if (it) "1" else "0" }

fun decodeEffects(s: String): DisplayEffects? {
    if (s.length != 4 || s.any { it != '0' && it != '1' }) return null
    return DisplayEffects(s[0] == '1', s[1] == '1', s[2] == '1', s[3] == '1')
}
