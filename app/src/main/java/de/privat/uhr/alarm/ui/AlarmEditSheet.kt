package de.privat.uhr.alarm.ui

import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.ModalBottomSheetProperties
import de.privat.uhr.core.alarm.TimeEntry
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.common.formatDurationShort
import de.privat.uhr.common.rememberRingtonePicker
import de.privat.uhr.common.ringtoneTitle
import de.privat.uhr.common.is24h
import de.privat.uhr.core.alarm.durationUntil
import de.privat.uhr.core.alarm.nextTrigger
import kotlinx.coroutines.delay
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditSheet(
    initial: AlarmEntity,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (AlarmEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var draft by remember(initial) { mutableStateOf(initial) }
    // Eintippen: null = Drehrollen-Modus, sonst die bisher getippten Ziffern.
    var typed by remember { mutableStateOf<String?>(null) }
    var beforeTyping by remember { mutableStateOf(initial.hour to initial.minute) }
    val entry = typed?.let(::TimeEntry)
    fun type(next: TimeEntry) {
        typed = next.digits
        next.toTime()?.let { t -> draft = draft.copy(hour = t.hour, minute = t.minute) }
        if (next.isComplete) typed = null
    }
    var nameDialog by remember { mutableStateOf(false) }
    var snoozeDialog by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(15_000); now = System.currentTimeMillis() } }

    val pickRingtone = rememberRingtonePicker { draft = draft.copy(ringtoneUri = it) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Beim Eintippen schließt „Zurück“ nur den Nummernblock (BackHandler oben), nicht das Sheet.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = typed == null),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        // Das Sheet ist ein eigenes Fenster: „Zurück“ muss an dessen Dispatcher hängen, nicht an der Activity.
        val sheetBack = LocalView.current.findViewTreeOnBackPressedDispatcherOwner()
        if (sheetBack != null) {
            CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides sheetBack) {
                BackHandler(enabled = typed != null) {
                    draft = draft.copy(hour = beforeTyping.first, minute = beforeTyping.second)
                    typed = null
                }
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
        ) {
            WheelTimePicker(
                hour = draft.hour,
                minute = draft.minute,
                is24h = is24h(context),
                onChange = { h, m -> draft = draft.copy(hour = h, minute = m) },
                invalid = entry != null && entry.digits.isNotEmpty() && entry.toTime() == null,
                onTapCenter = {
                    if (typed == null) {
                        beforeTyping = draft.hour to draft.minute
                        typed = ""
                    } else typed = null
                },
            )
            val zNow = remember(now, draft) { ZonedDateTime.now() }
            val next = nextTrigger(draft.hour, draft.minute, draft.weekdays, zNow)
            Text(
                stringResource(R.string.rings_in, formatDurationShort(context, durationUntil(next, zNow))),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (entry != null) {
                TimeNumberPad(
                    onDigit = { d -> type(TimeEntry(entry.digits).apply { push(d) }) },
                    onBackspace = { type(TimeEntry(entry.digits).apply { backspace() }) },
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            } else {
                WeekdayChips(draft.weekdays, onToggle = { d -> draft = draft.copy(days = draft.weekdays.toggle(d).mask) })
                Spacer(Modifier.height(24.dp))

                Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column {
                        SettingRow(Icons.AutoMirrored.Outlined.Label, stringResource(R.string.alarm_name), draft.label.ifBlank { stringResource(R.string.none) }) { nameDialog = true }
                        SettingRow(Icons.Outlined.MusicNote, stringResource(R.string.sound), ringtoneTitle(context, draft.ringtoneUri)) {
                            pickRingtone(draft.ringtoneUri)
                        }
                        SettingRow(
                            Icons.Outlined.Snooze, stringResource(R.string.snooze),
                            pluralStringResource(R.plurals.minutes, draft.snoozeMinutes, draft.snoozeMinutes),
                        ) { snoozeDialog = true }
                        SettingRow(
                            Icons.Outlined.Vibration, stringResource(R.string.vibrate), null,
                            trailing = { Switch(checked = draft.vibrate, onCheckedChange = { draft = draft.copy(vibrate = it) }) },
                        ) { draft = draft.copy(vibrate = !draft.vibrate) }
                    }
                }

            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isNew) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) }
                }
                Button(onClick = { onSave(draft) }, modifier = Modifier.height(56.dp).width(160.dp)) {
                    Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (nameDialog) NameDialog(draft.label, onDismiss = { nameDialog = false }) { draft = draft.copy(label = it.trim()); nameDialog = false }
    if (snoozeDialog) SnoozeDialog(draft.snoozeMinutes, onDismiss = { snoozeDialog = false }) { draft = draft.copy(snoozeMinutes = it); snoozeDialog = false }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String?,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f).width(12.dp))
        if (value != null) {
            Text(
                value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.padding(start = 12.dp).weight(2f, fill = false),
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun NameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.alarm_name)) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it.take(40) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Snooze length picker, also used for the bedtime wake-up alarm. */
@Composable
internal fun SnoozeDialog(current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var minutes by remember { mutableIntStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.snooze_interval)) },
        text = { SnoozeWheelPicker(minutes, AlarmEntity.MAX_SNOOZE, onChange = { minutes = it }) },
        confirmButton = { TextButton(onClick = { onPick(minutes) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
