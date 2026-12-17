package de.privat.uhr.bedtime

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import de.privat.uhr.common.Graph
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.TileState
import de.privat.uhr.core.bedtime.tileState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

/** Quick Settings tile: starts or ends tonight's bedtime mode. It redraws itself after a tap and after every load. */
class BedtimeTileService : TileService() {

    override fun onStartListening() {
        val config = Graph.bedtime.config.value
        if (config != null) {
            render(config)
        } else {
            // Never block the main thread: draw the tile once the config is loaded.
            Graph.scope.launch {
                Graph.bedtime.load()
                renderFresh()
            }
        }
    }

    override fun onClick() {
        Graph.scope.launch {
            val config = Graph.bedtime.config.value ?: Graph.bedtime.load()
            if (config.tileState(ZonedDateTime.now()) == TileState.ACTIVE) {
                Graph.bedtimeEngine.endTonight()
            } else {
                Graph.bedtimeEngine.startNow()
            }
            // requestListeningState does not re-run onStartListening while the shade is open.
            renderFresh()
        }
    }

    private suspend fun renderFresh() = withContext(Dispatchers.Main) {
        Graph.bedtime.config.value?.let { render(it) }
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
