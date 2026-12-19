package de.privat.uhr.alarm.ring

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.R
import de.privat.uhr.common.Notifications
import java.time.LocalDate

/**
 * The way back to "How do you feel right now?" when the lock screen or another app covered it.
 * Stays until the question is answered or skipped, or the notification is swiped away.
 */
object MoodNotification {
    /** [day] is the morning the answer counts for, however late it comes. */
    @Suppress("MissingPermission")
    fun show(context: Context, day: LocalDate) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context, Notifications.ID_MOOD, RingActivity.moodIntent(context, day),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, Notifications.CH_ALARM_INFO)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.mood_question))
            .setContentIntent(open)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        nm.notify(Notifications.ID_MOOD, n)
    }

    fun cancel(context: Context) = NotificationManagerCompat.from(context).cancel(Notifications.ID_MOOD)
}
