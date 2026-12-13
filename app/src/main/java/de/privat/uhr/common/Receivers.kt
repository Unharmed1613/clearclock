package de.privat.uhr.common

import android.content.BroadcastReceiver
import kotlinx.coroutines.launch

/** Führt [block] nach onReceive weiter aus, ohne dass der Prozess vorher beendet wird. */
fun BroadcastReceiver.launchAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    Graph.scope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}
