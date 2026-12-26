package de.privat.uhr.timer

import java.util.Locale
import de.privat.uhr.core.format.withLocalDigits
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.privat.uhr.ClockActivity
import de.privat.uhr.R
import de.privat.uhr.common.Notifications
import de.privat.uhr.core.format.formatCountdown
import de.privat.uhr.core.timer.TimerState
import de.privat.uhr.core.timer.timerChipText
import de.privat.uhr.timer.data.TimerEntity
import de.privat.uhr.ui.Destination

/**
 * Eine fortlaufende Benachrichtigung pro Timer, voll sichtbar auf dem Sperrbildschirm,
 * gruppiert ab zwei Timern. Ab Android 16 als Live Update (Chip in der Statusleiste).
 */
object TimerNotification {
    private const val TAG = "timer"
    private const val GROUP = "de.privat.uhr.timers"
    private const val ID_SUMMARY = 0

    @Suppress("MissingPermission")
    fun showAll(context: Context, all: List<TimerEntity>, now: Long) {
        val nm = NotificationManagerCompat.from(context)
        // Benachrichtigungen gelöschter Timer entfernen.
        val keep = all.map { it.id.toInt() }.toSet()
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.tag == TAG && it.id != ID_SUMMARY && it.id !in keep }
            .forEach { nm.cancel(TAG, it.id) }
        if (all.size < 2) nm.cancel(TAG, ID_SUMMARY)
        if (!nm.areNotificationsEnabled()) return
        all.forEach { nm.notify(TAG, it.id.toInt(), build(context, it, now, grouped = all.size >= 2)) }
        if (all.size >= 2) {
            nm.notify(
                TAG, ID_SUMMARY,
                NotificationCompat.Builder(context, Notifications.CH_TIMER)
                    .setSmallIcon(R.drawable.ic_stat_timer)
                    .setContentTitle(context.resources.getQuantityString(R.plurals.timers_running, all.size, all.size))
                    .setContentIntent(open(context))
                    .setGroup(GROUP).setGroupSummary(true)
                    .setOngoing(true).setSilent(true)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .build(),
            )
        }
    }

    private fun build(context: Context, t: TimerEntity, now: Long, grouped: Boolean): android.app.Notification {
        val s = t.state
        val remaining = s.remaining(now)
        val b = NotificationCompat.Builder(context, Notifications.CH_TIMER)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(timerTitle(context, t))
            .setContentIntent(open(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setRequestPromotedOngoing(true)
            .setSortKey("%020d".format(Locale.ROOT, t.createdAt))
        if (grouped) b.setGroup(GROUP)
        if (t.label.isNotBlank()) b.setSubText(timerLabel(context, t.durationMillis))

        when {
            s.isRunning && remaining > 0 -> {
                b.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(s.endAtEpochMillis!!)
                    .setShowWhen(true)
                    .setStyle(progressStyle(s, now))
                    .addAction(0, context.getString(R.string.pause), action(context, TimerReceiver.ACTION_PAUSE, t.id))
                    .addAction(0, context.getString(R.string.plus_one_minute).withLocalDigits(), action(context, TimerReceiver.ACTION_PLUS, t.id))
                    .addAction(0, context.getString(R.string.delete), action(context, TimerReceiver.ACTION_DELETE, t.id))
            }
            s.isRunning -> {
                b.setContentText(context.getString(R.string.timer_done))
                    .setUsesChronometer(true)
                    .setWhen(s.endAtEpochMillis!!)
                    .addAction(0, context.getString(R.string.plus_one_minute).withLocalDigits(), action(context, TimerReceiver.ACTION_PLUS, t.id))
                    .addAction(0, context.getString(R.string.stop), action(context, TimerReceiver.ACTION_DELETE, t.id))
            }
            else -> {
                b.setContentText(context.getString(R.string.paused_at, formatCountdown(remaining)))
                    .setShowWhen(false)
                    .setShortCriticalText(timerChipText(s, context.getString(R.string.timer_chip_paused)))
                    .setStyle(progressStyle(s, now))
                    .addAction(0, context.getString(R.string.resume), action(context, TimerReceiver.ACTION_RESUME, t.id))
                    .addAction(0, context.getString(R.string.delete), action(context, TimerReceiver.ACTION_DELETE, t.id))
            }
        }
        return b.build()
    }

    private fun progressStyle(s: TimerState, now: Long): NotificationCompat.ProgressStyle {
        val total = s.totalMillis.coerceAtLeast(1)
        val elapsed = (total - s.remaining(now)).coerceIn(0, total)
        return NotificationCompat.ProgressStyle()
            .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(1000)))
            .setProgress((elapsed * 1000 / total).toInt())
    }

    /** Opens the timer tab; also used by the Quick Settings tile. */
    fun openIntent(context: Context): Intent =
        Intent(context, ClockActivity::class.java).putExtra(ClockActivity.EXTRA_TAB, Destination.TIMER.name)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun open(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 2, openIntent(context),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Aktion + requestCode = Timer-ID → je Timer und Aktion ein eigener PendingIntent. */
    private fun action(context: Context, a: String, id: Long) = PendingIntent.getBroadcast(
        context, id.toInt(), Intent(context, TimerReceiver::class.java).setAction(a).putExtra(TimerReceiver.EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
