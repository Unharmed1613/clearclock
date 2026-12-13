package de.privat.uhr

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import de.privat.uhr.ui.AppNav
import de.privat.uhr.ui.Destination
import de.privat.uhr.ui.theme.UhrTheme

class MainActivity : ComponentActivity() {
    /** Tab, der durch Antippen einer Benachrichtigung angefordert wurde. */
    private val requestedTab = mutableStateOf<Destination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestedTab.value = tabFrom(intent)
        setContent {
            UhrTheme { AppNav(requested = requestedTab.value, onRequestHandled = { requestedTab.value = null }) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        tabFrom(intent)?.let { requestedTab.value = it }
    }

    private fun tabFrom(i: Intent?): Destination? =
        i?.getStringExtra(EXTRA_TAB)?.let { name -> Destination.entries.firstOrNull { it.name == name } }

    companion object {
        const val EXTRA_TAB = "tab"
    }
}
