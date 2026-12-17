package de.privat.uhr.alarm.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.privat.uhr.ClockActivity
import de.privat.uhr.alarm.ring.AlarmReceiver

/** Plant Wecker mit setAlarmClock: exakt, Doze-fest, mit Wecker-Symbol in der Statusleiste. */
class AndroidAlarmScheduler(private val context: Context) : AlarmScheduler {
    private val am = context.getSystemService(AlarmManager::class.java)

    override fun schedule(alarmId: Long, triggerAtMillis: Long) {
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, ClockActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, show), operation(alarmId))
    }

    override fun cancel(alarmId: Long) {
        am.cancel(operation(alarmId))
    }

    private fun operation(alarmId: Long): PendingIntent = PendingIntent.getBroadcast(
        context, alarmId.toInt(),
        Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_FIRE).putExtra(AlarmReceiver.EXTRA_ID, alarmId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
