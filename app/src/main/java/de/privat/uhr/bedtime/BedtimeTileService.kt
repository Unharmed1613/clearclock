package de.privat.uhr.bedtime

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import de.privat.uhr.common.Graph
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.TileState
import de.privat.uhr.core.bedtime.tileState
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Quick Settings tile: starts or ends tonight's bedtime mode. The engine refreshes it after every sync. */
class BedtimeTileService : TileService() {

    override fun onStartListening() {
        val config = Graph.bedtime.config.value
        if (config != null) {
            render(config)
        } else {
            // Never block the main thread: show the tile once the config is loaded.
            Graph.scope.launch {
                Graph.bedtime.load()
                try {
                    requestListeningState(applicationContext, android.content.ComponentName(applicationContext, BedtimeTileService::class.java))
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onClick() {
        val config = Graph.bedtime.config.value ?: return
        val active = config.tileState(ZonedDateTime.now()) == TileState.ACTIVE
        Graph.scope.launch {
            if (active) Graph.bedtimeEngine.endTonight() else Graph.bedtimeEngine.startNow()
        }
    }

    private fun render(config: BedtimeConfig) {
        val tile = qsTile ?: return
        tile.state = when (config.tileState(ZonedDateTime.now())) {
            TileState.ACTIVE -> Tile.STATE_ACTIVE
            TileState.INACTIVE -> Tile.STATE_INACTIVE
            TileState.UNAVAILABLE -> Tile.STATE_UNAVAILABLE
        }
        tile.updateTile()
    }
}
