package de.privat.uhr.alarm.ui

import android.Manifest
import android.app.NotificationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.privat.uhr.R
import de.privat.uhr.common.OemHints
import de.privat.uhr.common.XiaomiChecks
import de.privat.uhr.common.prefs
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState

private val XIAOMI_HINT_DONE = booleanPreferencesKey("xiaomi_hint_done")

/** Zeigt höchstens einen Hinweis, was einem zuverlässigen Wecker im Weg steht. */
@Composable
fun PermissionBanners(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        tick++
        if (!granted) OemHints.open(context, OemHints.notificationSettings(context))
    }
    val xiaomiDone by remember { context.prefs.data.map { it[XIAOMI_HINT_DONE] == true } }.collectAsState(initial = true)

    val notificationsOff = remember(tick) { !NotificationManagerCompat.from(context).areNotificationsEnabled() }
    // Bei jeder Rückkehr in die App neu prüfen → Hinweis verschwindet von selbst, sobald alles erlaubt ist.
    val xiaomiMissing = remember(tick) { if (OemHints.isXiaomi) XiaomiChecks.missing(context) else emptyList() }
    val fullScreenOff = remember(tick) {
        Build.VERSION.SDK_INT >= 34 && !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }

    when {
        notificationsOff -> Banner(
            stringResource(R.string.hint_notifications), stringResource(R.string.allow), modifier,
            onAction = {
                if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else OemHints.open(context, OemHints.notificationSettings(context))
            },
        )
        fullScreenOff -> Banner(
            stringResource(R.string.hint_full_screen), stringResource(R.string.allow), modifier,
            onAction = { OemHints.open(context, OemHints.fullScreenSettings(context)) },
        )
        xiaomiMissing.isNotEmpty() && !xiaomiDone -> {
            val lines = xiaomiMissing.map { stringResource(it.label) }
            val needsPerms = XiaomiChecks.Item.LOCK_SCREEN in xiaomiMissing || XiaomiChecks.Item.BACKGROUND_POPUP in xiaomiMissing
            Banner(
                stringResource(R.string.hint_xiaomi) + lines.joinToString("") { "\n• $it" },
                buildList {
                    if (XiaomiChecks.Item.AUTOSTART in xiaomiMissing)
                        add(stringResource(R.string.open_autostart) to { OemHints.open(context, OemHints.autostartIntent(context)) })
                    if (XiaomiChecks.Item.BATTERY in xiaomiMissing)
                        add(stringResource(R.string.open_battery) to {
                            OemHints.open(context, XiaomiChecks.batteryRequestIntent(context))
                        })
                    if (needsPerms)
                        add(stringResource(R.string.open_permissions) to { OemHints.open(context, OemHints.miuiPermissionsIntent(context)) })
                },
                modifier,
                onClose = { scope.launch { context.prefs.edit { it[XIAOMI_HINT_DONE] = true } } },
            )
        }
    }
}

@Composable
private fun Banner(text: String, action: String, modifier: Modifier, onAction: () -> Unit) {
    Banner(text, listOf(action to onAction), modifier, onClose = null)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Banner(text: String, actions: List<Pair<String, () -> Unit>>, modifier: Modifier, onClose: (() -> Unit)? = null) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(24.dp), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(end = 8.dp))
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                if (onClose != null) TextButton(
                    onClick = onClose,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
                ) { Text(stringResource(R.string.done)) }
                actions.forEach { (label, onAction) -> FilledTonalButton(onClick = onAction) { Text(label) } }
            }
        }
    }
}

private val XiaomiChecks.Item.label: Int
    get() = when (this) {
        XiaomiChecks.Item.AUTOSTART -> R.string.xiaomi_autostart
        XiaomiChecks.Item.BATTERY -> R.string.xiaomi_battery
        XiaomiChecks.Item.LOCK_SCREEN -> R.string.xiaomi_lock_screen
        XiaomiChecks.Item.BACKGROUND_POPUP -> R.string.xiaomi_background_popup
    }
