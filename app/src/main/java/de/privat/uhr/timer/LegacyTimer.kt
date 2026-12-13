package de.privat.uhr.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import de.privat.uhr.common.Notifications
import de.privat.uhr.core.timer.TimerState
import kotlinx.coroutines.flow.first

/** Bis Version 1.2 gab es genau einen Timer im DataStore – hier wird er einmalig übernommen. */
object LegacyTimer {
    private val DURATION = longPreferencesKey("timer_duration")
    private val TOTAL = longPreferencesKey("timer_total")
    private val END_AT = longPreferencesKey("timer_end_at")
    private val PAUSED = longPreferencesKey("timer_paused_remaining")

    suspend fun takeOver(context: Context, prefs: DataStore<Preferences>, repo: TimerRepository) {
        val p = prefs.data.first()
        val d = p[DURATION] ?: return
        val old = TimerState(d, p[TOTAL] ?: d, p[END_AT], p[PAUSED])
        prefs.edit { e -> listOf(DURATION, TOTAL, END_AT, PAUSED).forEach { e.remove(it) } }
        // Alten Alarm (requestCode 0, ohne ID) und alte Benachrichtigung entfernen.
        PendingIntent.getBroadcast(
            context, 0, Intent(context, TimerReceiver::class.java).setAction(TimerReceiver.ACTION_FIRE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )?.let { context.getSystemService(AlarmManager::class.java).cancel(it) }
        NotificationManagerCompat.from(context).cancel(Notifications.ID_TIMER)
        repo.importLegacy(old)
    }
}
