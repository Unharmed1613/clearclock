package de.privat.uhr.common

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import de.privat.uhr.R

object Notifications {
    const val CH_RING = "ring"
    const val CH_ALARM_INFO = "alarm_info"
    const val CH_TIMER = "timer_running"
    const val CH_STOPWATCH = "stopwatch"
    const val CH_BEDTIME = "bedtime"
    const val CH_SUNRISE = "sunrise"

    const val ID_RING = 1
    const val ID_TIMER = 2
    const val ID_STOPWATCH = 3
    const val ID_BEDTIME_REMINDER = 4
    const val ID_SUNRISE = 5
    const val ID_MOOD = 6
    fun idSnoozed(alarmId: Long) = 1000 + alarmId.toInt()
    fun idMissed(alarmId: Long) = 2000 + alarmId.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val ring = NotificationChannel(CH_RING, context.getString(R.string.channel_ring), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null) // Ton kommt vom Ringer, nicht vom Kanal
            enableVibration(false)
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        val info = NotificationChannel(CH_ALARM_INFO, context.getString(R.string.channel_alarm_info), NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null as AudioAttributes?)
        }
        val timer = NotificationChannel(CH_TIMER, context.getString(R.string.channel_timer), NotificationManager.IMPORTANCE_LOW).apply {
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        val sw = NotificationChannel(CH_STOPWATCH, context.getString(R.string.channel_stopwatch), NotificationManager.IMPORTANCE_LOW).apply {
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        val bedtime = NotificationChannel(CH_BEDTIME, context.getString(R.string.channel_bedtime), NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null as AudioAttributes?)
        }
        // High importance is what lets the system launch the sunrise as a full-screen intent; it stays silent.
        val sunrise = NotificationChannel(CH_SUNRISE, context.getString(R.string.channel_sunrise), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null as AudioAttributes?)
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(listOf(ring, info, timer, sw, bedtime, sunrise))
    }
}
