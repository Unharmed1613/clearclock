package de.privat.uhr.bedtime.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.alarm.ui.WheelTimePicker
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatDurationShort
import de.privat.uhr.common.is24h
import de.privat.uhr.core.bedtime.BEDTIME_CYCLES
import de.privat.uhr.core.bedtime.CYCLE_MINUTES
import de.privat.uhr.core.bedtime.NightTimes
import de.privat.uhr.core.bedtime.WAKE_CYCLES
import de.privat.uhr.core.bedtime.bedtimesFor
import de.privat.uhr.core.bedtime.wakeTimesFrom
import de.privat.uhr.ui.theme.digitsStyle
import java.time.Duration
import java.time.LocalTime

/**
 * Bedtimes that fit whole 90-minute cycles before a wake time (one tap makes them the default for every night not
 * changed by hand), or wake times for going to bed now (display only).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepCyclesSheet(defaultWake: LocalTime, onDismiss: () -> Unit, onApply: (NightTimes) -> Unit) {
    val context = LocalContext.current
    var sleepNow by rememberSaveable { mutableStateOf(false) }
    var wake by remember { mutableStateOf(defaultWake) }
    var confirming by remember { mutableStateOf<LocalTime?>(null) }
    val now = remember { LocalTime.now() }
    fun clock(t: LocalTime) = formatClock(context, t.hour, t.minute)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.cycles_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp, bottom = 16.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = !sleepNow, onClick = { sleepNow = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text(stringResource(R.string.cycles_wake_at))
                }
                SegmentedButton(selected = sleepNow, onClick = { sleepNow = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text(stringResource(R.string.cycles_sleep_now))
                }
            }
            Spacer(Modifier.height(16.dp))
            if (!sleepNow) {
                WheelTimePicker(
                    hour = wake.hour,
                    minute = wake.minute,
                    is24h = is24h(context),
                    onChange = { h, m -> wake = LocalTime.of(h, m) },
                    onTapCenter = {},
                )
                Spacer(Modifier.height(8.dp))
                bedtimesFor(wake).zip(BEDTIME_CYCLES).forEach { (bed, cycles) ->
                    CycleRow(clock(bed), cycles) { confirming = bed }
                }
            } else {
                wakeTimesFrom(now).zip(WAKE_CYCLES).forEach { (w, cycles) -> CycleRow(clock(w), cycles, onClick = null) }
            }
            Text(
                stringResource(R.string.cycles_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 24.dp),
            )
        }
    }

    confirming?.let { bed ->
        AlertDialog(
            onDismissRequest = { confirming = null },
            text = { Text(stringResource(R.string.cycles_apply_confirm, clock(bed), clock(wake))) },
            confirmButton = {
                TextButton(onClick = { confirming = null; onApply(NightTimes(bed, wake)) }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { confirming = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** One suggested time with the sleep it gives; tappable when [onClick] is set. */
@Composable
private fun CycleRow(time: String, cycles: Int, onClick: (() -> Unit)?) {
    val context = LocalContext.current
    val sleep = formatDurationShort(context, Duration.ofMinutes((cycles * CYCLE_MINUTES).toLong()))
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(time, style = digitsStyle(28), modifier = Modifier.weight(1f))
        Text(sleep, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}
