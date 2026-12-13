package de.privat.uhr.common

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

/** Eine DataStore-Instanz für die ganze App, im Geräteschutz-Speicher (siehe [Graph.storage]). */
@Suppress("UnusedReceiverParameter")
val Context.prefs: DataStore<Preferences> get() = Graph.prefs
