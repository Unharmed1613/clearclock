package de.privat.uhr.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.privat.uhr.ClockActivity
import de.privat.uhr.alarm.ring.RingService
import de.privat.uhr.timer.data.TimerEntity

class AndroidTimerEffects(private val context: Context) : TimerEffects {
    private val am = context.getSystemService(AlarmManager::class.java)

    override fun schedule(id: Long, atMillis: Long) {
        val show = PendingIntent.getActivity(context, 1, Intent(context, ClockActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), fire(id))
    }

    override fun cancel(id: Long) = am.cancel(fire(id))

    override fun show(all: List<TimerEntity>, now: Long) = TimerNotification.showAll(context, all, now)

    override fun stoppedRinging(id: Long) = RingService.timerStopped(context, id)

    private fun fire(id: Long) = PendingIntent.getBroadcast(
        context, REQ_BASE + id.toInt(),
        Intent(context, TimerReceiver::class.java).setAction(TimerReceiver.ACTION_FIRE).putExtra(TimerReceiver.EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val REQ_BASE = 10_000
    }
}
