package de.privat.uhr.bedtime.sunrise

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.R
import de.privat.uhr.common.Notifications
import de.privat.uhr.common.formatClockMillis

/** The full-screen notification that opens [SunriseActivity] over the lock screen. */
object SunriseNotifications {
    /** Own request code; 0-4 are taken (see BedtimeNotifications). */
    private const val REQUEST_OPEN = 5
    /** The sunrise stays at most this long after the wake time. */
    const val AFTER_WAKE_MILLIS = 60_000L

    /** The phone is unlocked and in use: no light in the face of someone who is awake. */
    fun phoneInUse(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return power.isInteractive && !keyguard.isKeyguardLocked
    }

    @Suppress("MissingPermission")
    fun show(context: Context, startMillis: Long, wakeMillis: Long) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context, REQUEST_OPEN,
            SunriseActivity.intent(context, startMillis, wakeMillis),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, Notifications.CH_SUNRISE)
            .setSmallIcon(R.drawable.ic_bedtime)
            .setContentTitle(context.getString(R.string.bedtime_sunrise))
            .setContentText(formatClockMillis(context, wakeMillis))
            // An alarm-category notification passes the bedtime Do Not Disturb mode, which allows alarms.
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setFullScreenIntent(open, true)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter((wakeMillis + AFTER_WAKE_MILLIS - System.currentTimeMillis()).coerceAtLeast(1L))
            .build()
        nm.notify(Notifications.ID_SUNRISE, n)
    }

    fun cancel(context: Context) = NotificationManagerCompat.from(context).cancel(Notifications.ID_SUNRISE)
}
