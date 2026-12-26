package de.privat.uhr.timer

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import de.privat.uhr.R
import de.privat.uhr.common.Graph
import de.privat.uhr.core.format.formatCountdown
import de.privat.uhr.core.timer.TimerTile
import de.privat.uhr.core.timer.timerTile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Quick Settings tile: shows the time left on the next timer and opens the timer tab. Counts only while it is visible. */
class TimerTileService : TileService() {
    private var updates: Job? = null

    override fun onStartListening() {
        updates?.cancel()
        updates = Graph.scope.launch(Dispatchers.Main) {
            Graph.timer.timers
                .catch { Log.w(TAG, "timer tile could not load the timers", it) }
                .collectLatest { timers ->
                    while (true) {
                        val content = timerTile(timers.map { it.state }, System.currentTimeMillis())
                        render(content)
                        if (content !is TimerTile.Running) break
                        delay(content.millisToNextChange)
                    }
                }
        }
    }

    override fun onStopListening() {
        updates?.cancel()
    }

    override fun onDestroy() {
        updates?.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        if (isLocked) unlockAndRun(::openTimers) else openTimers()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openTimers() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(TimerNotification.open(this))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(TimerNotification.openIntent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun render(content: TimerTile) {
        val tile = qsTile ?: return
        val name = getString(R.string.tab_timer)
        val detail = when (content) {
            TimerTile.Idle -> null
            TimerTile.Done -> getString(R.string.timer_done)
            is TimerTile.Running -> formatCountdown(content.remainingMillis)
            // Short, so that the time is not cut off in the narrow tile.
            is TimerTile.Paused -> "${getString(R.string.timer_chip_paused)} · ${formatCountdown(content.remainingMillis)}"
        }
        tile.state = if (content is TimerTile.Running || content == TimerTile.Done) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = name
            tile.subtitle = detail
        } else {
            // Android 8 and 9 have no second line.
            tile.label = detail ?: name
        }
        tile.updateTile()
    }

    private companion object {
        const val TAG = "TimerTileService"
    }
}
