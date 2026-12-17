package de.privat.uhr

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import de.privat.uhr.alarm.schedule.rescheduleAlarms
import de.privat.uhr.common.AppIcons
import de.privat.uhr.common.Graph
import de.privat.uhr.ui.AppNav
import de.privat.uhr.ui.Destination
import de.privat.uhr.ui.theme.UhrTheme
import kotlinx.coroutines.launch

class ClockActivity : ComponentActivity() {
    /** Tab, der durch Antippen einer Benachrichtigung angefordert wurde. */
    private val requestedTab = mutableStateOf<Destination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestedTab.value = tabFrom(intent)
        // After an app icon change (AppIcons.reopenIntent) the app comes back on the Info screen.
        val openInfo = intent?.getBooleanExtra(AppIcons.EXTRA_OPEN_INFO, false) == true
        setContent {
            UhrTheme { AppNav(requested = requestedTab.value, onRequestHandled = { requestedTab.value = null }, openInfo = openInfo) }
        }
    }

    /**
     * Alarms and timers can exist without the system alarms behind them: after a restore from Google backup on a new
     * phone, or after a force stop. Only newer Android versions send a boot broadcast then, so set them again whenever
     * the app comes to the front.
     */
    override fun onStart() {
        super.onStart()
        Graph.scope.launch {
            rescheduleAlarms(applicationContext, whileAppOpens = true)
            Graph.timer.resync()
            Graph.stopwatch.onAppOpened()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        tabFrom(intent)?.let { requestedTab.value = it }
    }

    private fun tabFrom(i: Intent?): Destination? {
        // The system opens the bedtime zen rule's settings with the rule id and no tab of ours.
        val name = i?.getStringExtra(EXTRA_TAB)
            ?: TAB_BEDTIME.takeIf { i?.hasExtra(NotificationManager.EXTRA_AUTOMATIC_RULE_ID) == true }
        return name?.let { n -> Destination.entries.firstOrNull { it.name == n } }
    }

    companion object {
        const val EXTRA_TAB = "tab"
        const val TAB_BEDTIME = "BEDTIME"
    }
}
