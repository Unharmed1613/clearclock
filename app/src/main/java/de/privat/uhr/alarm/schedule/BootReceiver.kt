package de.privat.uhr.alarm.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.privat.uhr.alarm.ring.AlarmNotifications
import de.privat.uhr.common.Graph
import de.privat.uhr.common.launchAsync

/** Neustart (schon vor dem ersten Entsperren), Uhrzeit- oder Zeitzonenwechsel, App-Update → alle Wecker neu planen. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        launchAsync {
            val repo = Graph.alarms
            RescheduleAll(
                repo,
                // Kein Foreground-Service direkt aus BOOT_COMPLETED (Android 15) → in 2 s über AlarmManager klingeln.
                onRingNow = { id -> Graph.alarmScheduler.schedule(id, System.currentTimeMillis() + 2_000) },
                onMissed = { a -> AlarmNotifications.showMissed(context, a) },
            )()
            Graph.timer.resync()
            Graph.stopwatch.onBoot(bootBroadcast = intent.action in BOOT_ACTIONS)
        }
    }

    private companion object {
        val BOOT_ACTIONS = setOf(Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED)
    }
}
