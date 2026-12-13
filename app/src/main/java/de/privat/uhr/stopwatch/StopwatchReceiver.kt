package de.privat.uhr.stopwatch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.privat.uhr.common.Graph
import de.privat.uhr.common.launchAsync

class StopwatchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = Graph.stopwatch
        launchAsync {
            when (intent.action) {
                ACTION_PAUSE -> repo.pause()
                ACTION_RESUME -> repo.start()
                ACTION_LAP -> repo.lap()
                ACTION_RESET -> repo.reset()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "de.privat.uhr.action.SW_PAUSE"
        const val ACTION_RESUME = "de.privat.uhr.action.SW_RESUME"
        const val ACTION_LAP = "de.privat.uhr.action.SW_LAP"
        const val ACTION_RESET = "de.privat.uhr.action.SW_RESET"
    }
}
