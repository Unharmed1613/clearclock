package de.privat.uhr.alarm.ring

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.privat.uhr.common.Graph
import de.privat.uhr.timer.TimerReceiver
import de.privat.uhr.timer.timerTitle

/** Verbindung vom Klingel-Service zu den Timern. */
object TimerRingHooks {
    /** „Stopp“: alle gerade klingelnden Timer entfernen. */
    suspend fun onStop(ids: List<Long>) = ids.forEach { Graph.timer.delete(it) }

    /** Namen der klingelnden Timer, z. B. „Pizza, Timer: 10 Min.“ */
    suspend fun title(context: Context, ids: List<Long>): String =
        ids.mapNotNull { Graph.timer.get(it) }.joinToString(", ") { timerTitle(context, it) }

    fun plusMinuteIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 7, Intent(context, TimerReceiver::class.java).setAction(TimerReceiver.ACTION_PLUS_RINGING), PendingIntent.FLAG_IMMUTABLE,
    )
}
