package de.privat.uhr.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.HourglassFull
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import de.privat.uhr.R
import de.privat.uhr.alarm.ui.AlarmScreen
import de.privat.uhr.bedtime.ui.BedtimeScreen
import de.privat.uhr.info.InfoScreen
import de.privat.uhr.info.ThisApp
import de.privat.uhr.stopwatch.ui.StopwatchScreen
import de.privat.uhr.timer.ui.TimerScreen
import de.privat.uhr.worldclock.ui.WorldClockScreen

enum class Destination(
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    ALARM(R.string.tab_alarm, Icons.Outlined.Alarm, Icons.Filled.Alarm),
    WORLD_CLOCK(R.string.nav_world_clock, Icons.Outlined.Public, Icons.Filled.Public),
    STOPWATCH(R.string.tab_stopwatch, Icons.Outlined.Timer, Icons.Filled.Timer),
    TIMER(R.string.tab_timer, Icons.Outlined.HourglassEmpty, Icons.Filled.HourglassFull),

    /** Name must stay "BEDTIME": notifications and the zen rule open it through ClockActivity.TAB_BEDTIME. */
    BEDTIME(R.string.nav_bedtime, Icons.Outlined.Bedtime, Icons.Filled.Bedtime),
}

@Composable
fun AppNav(requested: Destination? = null, onRequestHandled: () -> Unit = {}, openInfo: Boolean = false) {
    var current by rememberSaveable { mutableStateOf(requested ?: Destination.ALARM) }
    var showInfo by rememberSaveable { mutableStateOf(openInfo) }
    LaunchedEffect(requested) {
        if (requested != null) { current = requested; showInfo = false; onRequestHandled() }
    }
    if (showInfo) {
        InfoScreen(ThisApp, onBack = { showInfo = false }, extra = { AppIconPicker() })
        return
    }
    val onInfo = { showInfo = true }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Destination.entries.forEach { d ->
                    val selected = d == current
                    NavigationBarItem(
                        selected = selected,
                        onClick = { current = d },
                        icon = { Icon(if (selected) d.selectedIcon else d.icon, contentDescription = null) },
                        label = { TabLabel(stringResource(d.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (current) {
            Destination.ALARM -> AlarmScreen(onInfo, m, onOpenBedtime = { current = Destination.BEDTIME })
            Destination.TIMER -> TimerScreen(onInfo, m)
            Destination.STOPWATCH -> StopwatchScreen(onInfo, m)
            Destination.WORLD_CLOCK -> WorldClockScreen(onInfo, m)
            Destination.BEDTIME -> BedtimeScreen(onInfo, m)
        }
    }
}

/** Five tabs share the bar: keep each label on one line and shrink it when a long word or a large font would wrap it. */
@Composable
private fun TabLabel(text: String) {
    val max = LocalTextStyle.current.fontSize
    Text(
        text,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = max, stepSize = 0.5.sp),
    )
}
