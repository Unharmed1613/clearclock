package de.privat.uhr.alarm.ring

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.ClockActivity
import de.privat.uhr.R
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.common.Notifications
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatClockMillis

object AlarmNotifications {
    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0, Intent(context, ClockActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    /** The bedtime alarm has no label of its own; it is shown as "Bedtime". */
    private fun labelText(context: Context, a: AlarmEntity): String? =
        if (a.kind == AlarmEntity.KIND_BEDTIME) context.getString(R.string.tab_bedtime) else a.label.ifBlank { null }

    @Suppress("MissingPermission")
    private fun post(context: Context, id: Int, n: Notification) {
        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            NotificationManagerCompat.from(context).notify(id, n)
        }
    }

    fun showMissed(context: Context, a: AlarmEntity, time: String = formatClock(context, a.hour, a.minute)) {
        val n = NotificationCompat.Builder(context, Notifications.CH_ALARM_INFO)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.missed_alarm, time))
            .setContentText(labelText(context, a))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        post(context, Notifications.idMissed(a.id), n)
    }

    fun showSnoozed(context: Context, a: AlarmEntity) {
        val until = a.snoozedUntil ?: return
        val dismiss = PendingIntent.getBroadcast(
            context, Notifications.idSnoozed(a.id),
            Intent(context, AlarmReceiver::class.java)
                .setAction(AlarmReceiver.ACTION_DISMISS_SNOOZED)
                .putExtra(AlarmReceiver.EXTRA_ID, a.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, Notifications.CH_ALARM_INFO)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.snoozed_until, formatClockMillis(context, until)))
            .setContentText(labelText(context, a))
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, context.getString(R.string.dismiss), dismiss)
            .build()
        post(context, Notifications.idSnoozed(a.id), n)
    }

    fun cancelSnoozed(context: Context, alarmId: Long) =
        NotificationManagerCompat.from(context).cancel(Notifications.idSnoozed(alarmId))
}
