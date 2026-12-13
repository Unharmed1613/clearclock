package de.privat.uhr.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.privat.uhr.alarm.ring.RingService
import de.privat.uhr.alarm.ring.RingWakeLock
import de.privat.uhr.common.Graph
import de.privat.uhr.common.launchAsync

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = Graph.timer
        val id = intent.getLongExtra(EXTRA_ID, -1)
        when (intent.action) {
            ACTION_FIRE -> {
                RingWakeLock.acquire(context)
                RingService.startTimer(context, id)
                launchAsync { repo.resync() } // Benachrichtigung auf „abgelaufen“
            }
            ACTION_PAUSE -> launchAsync { repo.pause(id) }
            ACTION_RESUME -> launchAsync { repo.resume(id) }
            ACTION_PLUS -> launchAsync { repo.plusMinute(id) }
            ACTION_DELETE -> launchAsync { repo.delete(id) }
            // „+1:00“ auf dem Klingel-Bildschirm: gilt für alle gerade abgelaufenen Timer.
            ACTION_PLUS_RINGING -> launchAsync { repo.ringing().forEach { repo.plusMinute(it.id) } }
        }
    }

    companion object {
        const val EXTRA_ID = "timer_id"
        const val ACTION_FIRE = "de.privat.uhr.action.TIMER_FIRE"
        const val ACTION_PAUSE = "de.privat.uhr.action.TIMER_PAUSE"
        const val ACTION_RESUME = "de.privat.uhr.action.TIMER_RESUME"
        const val ACTION_PLUS = "de.privat.uhr.action.TIMER_PLUS"
        const val ACTION_DELETE = "de.privat.uhr.action.TIMER_CLEAR"
        const val ACTION_PLUS_RINGING = "de.privat.uhr.action.TIMER_PLUS_RINGING"
    }
}
