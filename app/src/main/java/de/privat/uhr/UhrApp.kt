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
    }
}
