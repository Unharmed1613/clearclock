package de.privat.uhr.bedtime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.alarm.ui.WheelTimePicker
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatDurationShort
import de.privat.uhr.common.is24h
import de.privat.uhr.core.bedtime.NightTimes
import de.privat.uhr.core.bedtime.sleepDuration
import de.privat.uhr.ui.theme.digitsStyle
import java.time.LocalTime

/**
 * Bed and wake time of one night (or of the default). One wheel edits whichever of the two times is selected above it.
 * [onUseDefault] is null for the default itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NightEditSheet(
    title: String,
    initial: NightTimes,
    onDismiss: () -> Unit,
    onSave: (NightTimes) -> Unit,
    onUseDefault: (() -> Unit)?,
) {
    val context = LocalContext.current
    var draft by remember(initial) { mutableStateOf(initial) }
    var editingWake by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp, bottom = 16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeChoice(
                    icon = Icons.Outlined.Bedtime,
                    label = stringResource(R.string.bedtime_edit_bed),
                    time = formatClock(context, draft.bed.hour, draft.bed.minute),
                    selected = !editingWake,
                    onClick = { editingWake = false },
                    modifier = Modifier.weight(1f),
                )
                TimeChoice(
                    icon = Icons.Outlined.WbSunny,
                    label = stringResource(R.string.bedtime_edit_wake),
                    time = formatClock(context, draft.wake.hour, draft.wake.minute),
                    selected = editingWake,
                    onClick = { editingWake = true },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(20.dp))
            val shown = if (editingWake) draft.wake else draft.bed
            // A fresh wheel per time, so switching does not spin the old wheel to the other value.
            key(editingWake) {
                WheelTimePicker(
                    hour = shown.hour,
                    minute = shown.minute,
                    is24h = is24h(context),
                    onChange = { h, m ->
                        val t = LocalTime.of(h, m)
                        draft = if (editingWake) draft.copy(wake = t) else draft.copy(bed = t)
                    },
                    onTapCenter = {},
                )
            }
            Text(
                stringResource(R.string.bedtime_sleep_for, formatDurationShort(context, sleepDuration(draft))),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onUseDefault != null) {
                    TextButton(onClick = onUseDefault) {
                        Text(stringResource(R.string.bedtime_use_default), style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) }
                }
                Button(onClick = { onSave(draft) }, modifier = Modifier.height(56.dp).width(140.dp)) {
                    Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun TimeChoice(
    icon: ImageVector,
    label: String,
    time: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (selected) 28.dp else 20.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        modifier = modifier.semantics { role = Role.Tab; this.selected = selected },
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
            Text(time, style = digitsStyle(32, if (selected) FontWeight.Medium else FontWeight.Light), maxLines = 1)
        }
    }
}
