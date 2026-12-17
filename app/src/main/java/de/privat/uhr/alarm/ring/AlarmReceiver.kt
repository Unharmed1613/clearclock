package de.privat.uhr.alarm.ring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.common.Graph
import de.privat.uhr.common.Notifications
import de.privat.uhr.common.launchAsync

/** Empfängt den AlarmManager-Auslöser und Aktionen aus Benachrichtigungen. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        when (intent.action) {
            ACTION_FIRE -> {
                // CPU wach halten, bis der Service klingelt (Doze kann sonst dazwischen einschlafen).
                RingWakeLock.acquire(context)
                RingService.startAlarm(context, id)
            }
            ACTION_DISMISS_SNOOZED -> launchAsync {
                Graph.alarms.dismissSnooze(id)
                // The bedtime alarm's next sunrise was dropped while it snoozed; plan it again.
                if (Graph.alarms.get(id)?.kind == AlarmEntity.KIND_BEDTIME) Graph.bedtimeEngine.sync()
                NotificationManagerCompat.from(context).cancel(Notifications.idSnoozed(id))
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "de.privat.uhr.action.ALARM_FIRE"
        const val ACTION_DISMISS_SNOOZED = "de.privat.uhr.action.DISMISS_SNOOZED"
        const val EXTRA_ID = "alarm_id"
    }
}
