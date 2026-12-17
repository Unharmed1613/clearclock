package de.privat.uhr

import android.app.Application
import de.privat.uhr.common.Graph
import de.privat.uhr.common.Notifications
import kotlinx.coroutines.launch

class UhrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Notifications.createChannels(this)
        Graph.scope.launch { Graph.importLegacyTimer() }
        // Mood answers are kept for seven days only, also when no new answer comes in.
        Graph.scope.launch { runCatching { Graph.mood.prune() } }
    }
}
