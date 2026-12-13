package de.privat.uhr.stopwatch

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.MainActivity
import de.privat.uhr.R
import de.privat.uhr.common.Notifications
import de.privat.uhr.core.format.formatStopwatch
import de.privat.uhr.core.stopwatch.StopwatchState
import de.privat.uhr.ui.Destination

/** Benachrichtigung, solange die Stoppuhr nicht zurückgesetzt ist – sichtbar auf dem Sperrbildschirm. */
object StopwatchNotification {
    @Suppress("MissingPermission")
    fun update(context: Context, s: StopwatchState, nowElapsed: Long) {
        val nm = NotificationManagerCompat.from(context)
        if (s.isIdle || !nm.areNotificationsEnabled()) {
            nm.cancel(Notifications.ID_STOPWATCH)
            return
        }
        val elapsed = s.elapsed(nowElapsed)
        val b = NotificationCompat.Builder(context, Notifications.CH_STOPWATCH)
            .setSmallIcon(R.drawable.ic_stat_stopwatch)
            .setContentTitle(context.getString(R.string.tab_stopwatch))
            .setContentIntent(open(context))
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setRequestPromotedOngoing(true)
        if (s.isRunning) {
            b.setUsesChronometer(true)
                .setWhen(System.currentTimeMillis() - elapsed)
                .setShowWhen(true)
                .addAction(0, context.getString(R.string.stop_watch), action(context, StopwatchReceiver.ACTION_PAUSE))
                .addAction(0, context.getString(R.string.lap), action(context, StopwatchReceiver.ACTION_LAP))
                .addAction(0, context.getString(R.string.reset), action(context, StopwatchReceiver.ACTION_RESET))
        } else {
            b.setContentText(context.getString(R.string.paused_at, formatStopwatch(elapsed)))
                .setShortCriticalText(formatStopwatch(elapsed).substringBefore('.'))
                .setShowWhen(false)
                .addAction(0, context.getString(R.string.resume), action(context, StopwatchReceiver.ACTION_RESUME))
                .addAction(0, context.getString(R.string.reset), action(context, StopwatchReceiver.ACTION_RESET))
        }
        if (s.laps.isNotEmpty()) b.setSubText(context.resources.getQuantityString(R.plurals.lap_count, s.laps.size, s.laps.size))
        nm.notify(Notifications.ID_STOPWATCH, b.build())
    }

    private fun open(context: Context) = PendingIntent.getActivity(
        context, 3,
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, Destination.STOPWATCH.name)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(context: Context, a: String) = PendingIntent.getBroadcast(
        context, a.hashCode(), Intent(context, StopwatchReceiver::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE,
    )
}
