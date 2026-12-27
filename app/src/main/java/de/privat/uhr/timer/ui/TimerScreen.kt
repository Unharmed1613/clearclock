package de.privat.uhr.timer.ui

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.style.TextDirection
import de.privat.uhr.core.format.withLocalDigits
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import de.privat.uhr.timer.data.TimerEntity
import de.privat.uhr.timer.timerTitle
import de.privat.uhr.timer.TimerSound
import de.privat.uhr.timer.TimerQuickTimes
import de.privat.uhr.core.timer.QuickTimes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import de.privat.uhr.common.rememberRingtonePicker
import de.privat.uhr.common.ringtoneTitle
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.privat.uhr.R
import de.privat.uhr.core.format.formatCountdown
import de.privat.uhr.core.timer.TimerDigits
import de.privat.uhr.ui.ScreenHeader
import de.privat.uhr.ui.theme.digitsStyle
import kotlinx.coroutines.delay

@Composable
fun TimerScreen(onInfo: () -> Unit, modifier: Modifier = Modifier, vm: TimerViewModel = viewModel()) {
    val timers by vm.timers.collectAsStateWithLifecycle()
    val digits by vm.digits.collectAsStateWithLifecycle()
    val name by vm.name.collectAsStateWithLifecycle()
    val adding by vm.adding.collectAsStateWithLifecycle()
    val list = timers ?: return
    val showInput = list.isEmpty() || adding
    BackHandler(enabled = adding && list.isNotEmpty()) { vm.cancelAdding() }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            ScreenHeader(stringResource(R.string.tab_timer), onInfo, Modifier.padding(bottom = 12.dp)) {
                if (showInput && list.isNotEmpty()) {
                    IconButton(onClick = vm::cancelAdding) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
                }
            }
            AnimatedContent(showInput, label = "timer") { input ->
                if (input) TimerInput(digits, name, vm) else TimerList(list, vm)
            }
        }
        if (!showInput) {
            FloatingActionButton(
                containerColor = MaterialTheme.colorScheme.primary,
                onClick = vm::startAdding,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            ) { Icon(Icons.Rounded.Add, stringResource(R.string.add_timer)) }
        }
    }
}

@Composable
private fun TimerInput(d: TimerDigits, name: String, vm: TimerViewModel) {
    var naming by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        DigitsDisplay(d, Modifier.padding(top = 8.dp))
        val context = LocalContext.current
        val sound by TimerSound.uri.collectAsStateWithLifecycle(null)
        val soundTitle = remember(sound) { ringtoneTitle(context, sound) }
        val scope = rememberCoroutineScope()
        val pickSound = rememberRingtonePicker { uri -> scope.launch { TimerSound.set(uri) } }
        // Name und Ton nebeneinander, damit das Ziffernfeld nicht zusammengedrückt wird.
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { naming = true }, modifier = Modifier.widthIn(max = 220.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(name.ifBlank { stringResource(R.string.timer_name_add) }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = { pickSound(sound) }, modifier = Modifier.weight(1f, fill = false)) {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(soundTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (naming) NameDialog(name, onDismiss = { naming = false }) { vm.setName(it); naming = false }
        val quick by TimerQuickTimes.minutes.collectAsStateWithLifecycle(QuickTimes.DEFAULT)
        var editingSlot by remember { mutableStateOf<Int?>(null) }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quick.forEachIndexed { slot, m ->
                QuickButton(m, onClick = { vm.startQuick(m) }, onEdit = { editingSlot = slot }, modifier = Modifier.weight(1f))
            }
        }
        editingSlot?.let { slot ->
            QuickTimeDialog(quick[slot], onDismiss = { editingSlot = null }) {
                scope.launch { TimerQuickTimes.set(slot, it) }
                editingSlot = null
            }
        }
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "00", "0", "<")
        // Tastengröße aus dem freien Platz: immer Abstand zwischen den Reihen, nie gestauchte Kreise.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        val rowGap = 12.dp
        val keySize = minOf(76.dp, (maxHeight - rowGap * 3) / 4)
        // Number pads keep 1 2 3 from left to right in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
            keys.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { k ->
                        Surface(
                            onClick = {
                                when (k) {
                                    "<" -> vm.backspace()
                                    "00" -> vm.typeDoubleZero()
                                    else -> vm.type(k[0])
                                }
                            },
                            shape = CircleShape,
                            color = if (k == "<") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(keySize),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (k == "<") Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.delete_digit))
                                else Text(k.withLocalDigits(), style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                    }
                }
            }
        }
        }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = vm::startTyped,
            enabled = !d.isEmpty,
            modifier = Modifier.fillMaxWidth().height(64.dp).padding(bottom = 0.dp),
            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary),
        ) { Text(stringResource(R.string.start), style = MaterialTheme.typography.titleLarge) }
        Spacer(Modifier.height(16.dp))
    }
}

/** Left-to-right mark: keeps hours, minutes and seconds in this order next to Arabic unit letters. */
private const val LRM = "\u200E"

/** „01h 30m 00s“ – eingetippte Ziffern kräftig, Platzhalter-Nullen blass. */
@Composable
private fun DigitsDisplay(d: TimerDigits, modifier: Modifier = Modifier) {
    val padded = d.digits.padStart(6, '0').withLocalDigits()
    val typedFrom = 6 - d.digits.length
    val strong = MaterialTheme.colorScheme.tertiary
    val faint = MaterialTheme.colorScheme.outlineVariant
    val units = listOf(stringResource(R.string.unit_h), stringResource(R.string.unit_m), stringResource(R.string.unit_s))
    Text(
        buildAnnotatedString {
            for (g in 0..2) {
                for (i in g * 2 until g * 2 + 2) {
                    withStyle(SpanStyle(color = if (i >= typedFrom) strong else faint)) { append(padded[i]) }
                }
                append(LRM)
                withStyle(SpanStyle(fontSize = 22.sp, color = if (g * 2 + 1 >= typedFrom) MaterialTheme.colorScheme.primary else faint)) {
                    // Schmales Leerzeichen in Einheitengröße, damit h/m/s nicht an der Ziffer kleben.
                    append(" ")
                    append(units[g])
                    append(LRM)
                }
                if (g < 2) append(" ")
            }
        },
        style = digitsStyle(60, FontWeight.Medium).copy(textDirection = TextDirection.Ltr),
        modifier = modifier,
    )
}

@Composable
private fun rememberNow(t: TimerEntity): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(t) { while (true) { now = System.currentTimeMillis(); delay(100) } }
    return now
}

@Composable
private fun TimerButtons(t: TimerEntity, ringing: Boolean, vm: TimerViewModel, size: Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = { vm.plusMinute(t.id) }, modifier = size.widthIn(min = 120.dp)) {
            Text(stringResource(R.string.plus_one_minute).withLocalDigits(), style = MaterialTheme.typography.titleLarge)
        }
        if (ringing) {
            Button(onClick = { vm.delete(t.id) }, modifier = size) {
                Text(stringResource(R.string.stop), style = MaterialTheme.typography.titleLarge)
            }
        } else {
            FilledTonalIconButton(onClick = { vm.reset(t.id) }, modifier = size.aspectRatio(1f)) {
                Icon(Icons.Rounded.Replay, contentDescription = stringResource(R.string.reset))
            }
        }
    }
}

/** Alle Timer als kompakte Karten (auch bei nur einem), Platz unten für den „+“-Knopf. */
@Composable
private fun TimerList(list: List<TimerEntity>, vm: TimerViewModel) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 120.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(list, key = { it.id }) { TimerCard(it, vm, Modifier.animateItem()) }
    }
}

@Composable
private fun TimerCard(t: TimerEntity, vm: TimerViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val now = rememberNow(t)
    val s = t.state
    val ringing = s.isRinging(now)
    val colors = MaterialTheme.colorScheme
    val accent = if (ringing) colors.error else colors.primary
    var renaming by remember { mutableStateOf(false) }

    Surface(shape = RoundedCornerShape(28.dp), color = if (ringing) colors.errorContainer else colors.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).clickable(enabled = !ringing) { vm.togglePause(t) },
                    contentAlignment = Alignment.Center,
                ) {
                    CountdownRing(if (ringing) 1f else s.progress(now), accent, strokeWidth = 6.dp)
                    if (!ringing) {
                        Icon(
                            if (s.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (s.isRunning) R.string.pause else R.string.resume),
                            tint = accent, modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    EditableTitle(timerTitle(context, t), MaterialTheme.typography.titleMedium, colors.onSurfaceVariant, Modifier.offset(x = (-8).dp)) {
                        renaming = true
                    }
                    Text(
                        if (ringing) stringResource(R.string.timer_done) else formatCountdown(s.remaining(now)),
                        style = if (ringing) MaterialTheme.typography.titleLarge else digitsStyle(36, FontWeight.Medium),
                        color = if (ringing) colors.error else colors.onSurface,
                    )
                }
                IconButton(onClick = { vm.delete(t.id) }) { Icon(Icons.Rounded.Close, stringResource(R.string.delete)) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp), horizontalArrangement = Arrangement.End) {
                TimerButtons(t, ringing, vm, Modifier.height(48.dp))
            }
        }
    }
    if (renaming) NameDialog(t.label, onDismiss = { renaming = false }) { vm.rename(t.id, it); renaming = false }
}

/** Timername mit Stift – antippen öffnet den Umbenennen-Dialog. */
@Composable
private fun EditableTitle(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(CircleShape).clickable(onClickLabel = stringResource(R.string.rename), onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    }
}

/**
 * Quick-start button: tapping the time starts the timer, the pencil changes the time
 * (a long press on the time does too). The pencil is its own touch target.
 */
@Composable
private fun QuickButton(minutes: Int, onClick: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = ButtonDefaults.shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.height(52.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).fillMaxHeight().combinedClickable(
                    onClickLabel = stringResource(R.string.start),
                    onLongClickLabel = stringResource(R.string.quick_edit),
                    onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onEdit() },
                    onClick = onClick,
                ).padding(start = 12.dp, end = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Shrinks for long values like "999 min" instead of cutting them off.
                val style = MaterialTheme.typography.titleMedium
                Text(
                    stringResource(R.string.quick_minutes, minutes), style = style, maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
                )
            }
            Box(
                Modifier.width(44.dp).fillMaxHeight().clickable(onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Edit, contentDescription = stringResource(R.string.quick_edit),
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickTimeDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    // Old value selected and keyboard open, so typing replaces it right away.
    var field by remember { initial.toString().let { mutableStateOf(TextFieldValue(it, TextRange(0, it.length))) } }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val minutes = field.text.toIntOrNull()?.takeIf { it in 1..QuickTimes.MAX_MINUTES }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quick_edit)) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { v -> field = if (v.text.all(Char::isDigit) && v.text.length <= 3) v else field },
                singleLine = true,
                label = { Text(stringResource(R.string.quick_edit_minutes)) },
                supportingText = { Text(stringResource(R.string.quick_edit_range, QuickTimes.MAX_MINUTES)) },
                isError = minutes == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { minutes?.let(onConfirm) }),
                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { minutes?.let(onConfirm) }, enabled = minutes != null) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.alarm_name)) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(40) }, singleLine = true,
                placeholder = { Text(stringResource(R.string.timer_name_hint)) },
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
