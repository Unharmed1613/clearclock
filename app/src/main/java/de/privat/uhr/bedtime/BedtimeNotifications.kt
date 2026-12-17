package de.privat.uhr.bedtime

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.ClockActivity
import de.privat.uhr.R
import de.privat.uhr.common.Notifications
import de.privat.uhr.common.formatClockMillis
import de.privat.uhr.common.formatDurationShort
import de.privat.uhr.core.bedtime.needsChargingHint
import java.time.Duration
import java.time.ZonedDateTime

/** The two reminders before bed time: stage 1 ("start your routine") and stage 2 ("bedtime in ..."). */
object BedtimeNotifications {
    private const val REQUEST_OPEN = 4

    /** Returns true if the reminder was posted. */
    @Suppress("MissingPermission")
    fun showReminder(context: Context, stage: Int, bedAt: ZonedDateTime): Boolean {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return false
        // The reminder and its buttons belong to this night only: it disappears at bed time.
        val untilBed = Duration.between(ZonedDateTime.now(), bedAt)
        if (untilBed <= Duration.ZERO) return false
        val text = if (stage == 1) {
            context.getString(R.string.bedtime_reminder_1, formatClockMillis(context, bedAt.toInstant().toEpochMilli()))
        } else {
            context.getString(R.string.bedtime_reminder_2, formatDurationShort(context, untilBed))
        }
        val charge = needsCharging(context)
        val body = if (charge) text + "\n" + context.getString(R.string.bedtime_charge_hint) else text
        // Own request code: 0 (alarm clock info, alarm notifications), 1 (timer alarm clock info), 2 (timer) and
        // 3 (stopwatch) are taken, and an equal intent with the same code would share and overwrite the tab extra.
        val open = PendingIntent.getActivity(
            context, REQUEST_OPEN,
            Intent(context, ClockActivity::class.java).putExtra(ClockActivity.EXTRA_TAB, ClockActivity.TAB_BEDTIME)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, Notifications.CH_BEDTIME)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.channel_bedtime))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(untilBed.toMillis())
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, context.getString(R.string.bedtime_start_now), broadcast(context, BedtimeReceiver.ACTION_START_NOW))
            .addAction(0, context.getString(R.string.bedtime_skip_tonight), broadcast(context, BedtimeReceiver.ACTION_SKIP_TONIGHT))
            .build()
        nm.notify(Notifications.ID_BEDTIME_REMINDER, n)
        return true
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
