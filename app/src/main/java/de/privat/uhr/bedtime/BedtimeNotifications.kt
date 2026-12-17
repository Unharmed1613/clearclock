package de.privat.uhr.bedtime

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.MainActivity
import de.privat.uhr.R
import de.privat.uhr.common.Notifications
import de.privat.uhr.common.formatClockMillis
import de.privat.uhr.common.formatDurationShort
import de.privat.uhr.core.bedtime.needsChargingHint
import java.time.Duration
import java.time.ZonedDateTime

/** The two reminders before bed time: stage 1 ("start your routine") and stage 2 ("bedtime in ..."). */
object BedtimeNotifications {
    @Suppress("MissingPermission")
    fun showReminder(context: Context, stage: Int, bedAt: ZonedDateTime) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        val text = if (stage == 1) {
            context.getString(R.string.bedtime_reminder_1, formatClockMillis(context, bedAt.toInstant().toEpochMilli()))
        } else {
            val left = Duration.between(ZonedDateTime.now(), bedAt).coerceAtLeast(Duration.ZERO)
            context.getString(R.string.bedtime_reminder_2, formatDurationShort(context, left))
        }
        val charge = needsCharging(context)
        val body = if (charge) text + "\n" + context.getString(R.string.bedtime_charge_hint) else text
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_BEDTIME),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, Notifications.CH_BEDTIME)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.channel_bedtime))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, context.getString(R.string.bedtime_start_now), broadcast(context, BedtimeReceiver.ACTION_START_NOW))
            .addAction(0, context.getString(R.string.bedtime_skip_tonight), broadcast(context, BedtimeReceiver.ACTION_SKIP_TONIGHT))
            .build()
        nm.notify(Notifications.ID_BEDTIME_REMINDER, n)
    }

    fun cancel(context: Context) =
        NotificationManagerCompat.from(context).cancel(Notifications.ID_BEDTIME_REMINDER)

    private fun broadcast(context: Context, action: String) = PendingIntent.getBroadcast(
        context, action.hashCode(),
        Intent(context, BedtimeReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Sticky battery state, no permission needed. */
    private fun needsCharging(context: Context): Boolean {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return false
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return needsChargingHint(level * 100 / scale, charging)
    }
}
