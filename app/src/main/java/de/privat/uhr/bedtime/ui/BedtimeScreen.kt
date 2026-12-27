package de.privat.uhr.bedtime.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.privat.uhr.R
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.ui.SnoozeDialog
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatDayDate
import de.privat.uhr.common.formatDurationShort
import de.privat.uhr.common.rememberRingtonePicker
import de.privat.uhr.common.ringtoneTitle
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.DisplayEffects
import de.privat.uhr.core.bedtime.NightTimes
import de.privat.uhr.core.bedtime.MODE_LEAD_CHOICES
import de.privat.uhr.core.bedtime.REMINDER_CHOICES
import de.privat.uhr.core.bedtime.SUNRISE_CHOICES
import de.privat.uhr.core.bedtime.activeNight
import de.privat.uhr.core.bedtime.activePause
import de.privat.uhr.core.bedtime.isChanged
import de.privat.uhr.core.bedtime.isOff
import de.privat.uhr.core.bedtime.isSelectablePauseDate
import de.privat.uhr.core.bedtime.morningOf
import de.privat.uhr.core.bedtime.nightOrder
import de.privat.uhr.core.bedtime.sleepDuration
import de.privat.uhr.core.bedtime.cardInfo
import de.privat.uhr.ui.ScreenHeader
import de.privat.uhr.ui.theme.digitsStyle
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** What the night sheet edits: the default (null day) or one night, keyed by its evening. */
private data class Editing(val evening: DayOfWeek?)

@Composable
fun BedtimeScreen(onInfo: () -> Unit, modifier: Modifier = Modifier, vm: BedtimeViewModel = viewModel()) {
    val config by vm.config.collectAsStateWithLifecycle()
    val alarm by vm.alarm.collectAsStateWithLifecycle()
    val access by vm.dndAccess.collectAsStateWithLifecycle()
    val ruleId by vm.ruleId.collectAsStateWithLifecycle()
    val week by vm.week.collectAsStateWithLifecycle()
    val now = rememberMinuteNow()
    var editing by remember { mutableStateOf<Editing?>(null) }
    var cycles by rememberSaveable { mutableStateOf(false) }

    // Do Not Disturb access is granted in the system settings: look again whenever the screen comes back.
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item { ScreenHeader(stringResource(R.string.tab_bedtime), onInfo, Modifier.padding(bottom = 12.dp)) }
        val c = config ?: return@LazyColumn
        item { MasterCard(c, now, onToggle = vm::setEnabled, onEndTonight = { vm.endTonight() }) }
        if (!c.enabled) return@LazyColumn
        item {
            Section(stringResource(R.string.bedtime_schedule)) {
                ScheduleRows(
                    c,
                    onEdit = { editing = Editing(it) },
                    onBed = vm::setNightBed,
                    onAlarm = vm::setNightAlarm,
                )
                SettingRow(Icons.Outlined.Timelapse, stringResource(R.string.cycles_title)) { cycles = true }
            }
        }
        week?.takeIf { c.askMood && it.values.any { v -> v != null } }?.let { w ->
            item { Section(stringResource(R.string.mood_week)) { MoodReviewCard(w) } }
        }
        item {
            Section(stringResource(R.string.bedtime_reminders)) {
                RemindersRows(c, onFirst = vm::setReminder1, onSecond = vm::setReminder2)
            }
        }
        item {
            Section(stringResource(R.string.bedtime_dnd)) {
                DndRows(c, access, ruleId, onDnd = vm::setDnd, onLead = vm::setModeLead, onEffects = vm::setEffects)
            }
        }
        alarm?.let { a ->
            item {
                Section(stringResource(R.string.bedtime_alarm)) {
                    WakeAlarmRows(
                        a, c, now,
                        onEnabled = { vm.setAlarmEnabled(it) },
                        onSound = { vm.setAlarmSound(it) },
                        onVibrate = { vm.setAlarmVibrate(it) },
                        onSnooze = { vm.setAlarmSnooze(it) },
                        onDaysOff = { vm.setAlarmRingsOnDaysOff(it) },
                        onSunrise = vm::setSunrise,
                        onSunriseMinutes = vm::setSunriseMinutes,
                    )
                    MoodRows(c, onAskMood = vm::setAskMood, onDelete = { vm.deleteMoods() })
                }
            }
        }
        item {
            Section(stringResource(R.string.bedtime_pause)) {
                PauseRows(c, now.toLocalDate(), onPause = vm::setPause)
            }
        }
    }

    val c = config
    if (cycles && c != null) {
        SleepCyclesSheet(
            defaultWake = c.default.wake,
            onDismiss = { cycles = false },
            onApply = { cycles = false; vm.setDefault(it) },
        )
    }
    editing?.let { e ->
        if (c == null) return@let
        val day = e.evening
        NightEditSheet(
            title = if (day == null) stringResource(R.string.bedtime_every_night) else nightLabel(day),
            initial = if (day == null) c.default else c.nights[day]?.own ?: c.default,
            onDismiss = { editing = null },
            onSave = { t ->
                editing = null
                if (day == null) vm.setDefault(t) else vm.setNightTimes(day, t)
            },
            onUseDefault = day?.let { d -> { editing = null; vm.setNightTimes(d, null) } },
        )
    }
}

/** Now, renewed at the start of every minute while the screen is visible. */
@Composable
private fun rememberMinuteNow(): ZonedDateTime {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = ZonedDateTime.now()
                delay(60_000 - System.currentTimeMillis() % 60_000 + 20)
            }
        }
    }
    return now
}

@Composable
private fun nightLabel(evening: DayOfWeek): String {
    val locale = LocalConfiguration.current.locales[0]
    return stringResource(
        R.string.bedtime_range,
        evening.getDisplayName(TextStyle.SHORT, locale),
        morningOf(evening).getDisplayName(TextStyle.SHORT, locale),
    )
}

@Composable
private fun rangeText(times: NightTimes): String {
    val context = LocalContext.current
    return stringResource(
        R.string.bedtime_range,
        formatClock(context, times.bed.hour, times.bed.minute),
        formatClock(context, times.wake.hour, times.wake.minute),
    )
}

/** The big on/off card; while a night runs it says until when and offers to end it. */
@Composable
private fun MasterCard(c: BedtimeConfig, now: ZonedDateTime, onToggle: (Boolean) -> Unit, onEndTonight: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (c.enabled) colors.primaryContainer else colors.surfaceContainer, label = "master")
    val active = c.activeNight(now)
    val paused = c.activePause(now.toLocalDate())
    // Only the switch toggles: a stray tap on the card (or near "End tonight") must not switch bedtime off.
    Surface(
        shape = RoundedCornerShape(if (c.enabled) 36.dp else 24.dp),
        color = container,
        contentColor = if (c.enabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 24.dp, end = 20.dp, top = 20.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Bedtime, contentDescription = null, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(16.dp))
                val title = stringResource(R.string.bedtime_schedule)
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = if (c.enabled) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = c.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.semantics { contentDescription = title },
                )
            }
            val line = when {
                !c.enabled -> stringResource(R.string.bedtime_intro)
                active != null -> stringResource(
                    R.string.bedtime_active_until,
                    formatClock(context, active.wakeAt.hour, active.wakeAt.minute),
                )
                paused != null -> stringResource(R.string.bedtime_paused_until, formatDayDate(paused))
                else -> null
            }
            if (line != null) {
                Text(line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
            }
            if (c.enabled && active != null) {
                FilledTonalButton(
                    onClick = onEndTonight,
                    colors = ButtonDefaults.filledTonalButtonColors(colors.tertiaryContainer, colors.onTertiaryContainer),
                    modifier = Modifier.padding(top = 12.dp),
                ) {
                    Text(stringResource(R.string.bedtime_end_tonight))
                }
            }
        }
    }
}

/** A titled group of rows on one rounded surface. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 8.dp),
        )
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column { content() }
        }
    }
}

@Composable
private fun ScheduleRows(
    c: BedtimeConfig,
    onEdit: (DayOfWeek?) -> Unit,
    onBed: (DayOfWeek, Boolean) -> Unit,
    onAlarm: (DayOfWeek, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    // Default row: emphasised, with the sleep duration.
    Row(
        Modifier.fillMaxWidth().clickable { onEdit(null) }.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.bedtime_every_night), style = MaterialTheme.typography.titleMedium)
            Text(
                formatDurationShort(context, sleepDuration(c.default)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(rangeText(c.default), style = digitsStyle(22, FontWeight.Medium), color = MaterialTheme.colorScheme.primary)
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest)
    remember(locale) { nightOrder(WeekFields.of(locale).firstDayOfWeek) }.forEach { day ->
        NightRow(c, day, onEdit = { onEdit(day) }, onBed = { onBed(day, it) }, onAlarm = { onAlarm(day, it) })
    }
}

@Composable
private fun NightRow(c: BedtimeConfig, day: DayOfWeek, onEdit: () -> Unit, onBed: (Boolean) -> Unit, onAlarm: (Boolean) -> Unit) {
    val context = LocalContext.current
    val setting = c.nights[day] ?: return
    val off = c.isOff(day)
    val changed = c.isChanged(day)
    val times = setting.own ?: c.default
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(nightLabel(day), style = MaterialTheme.typography.titleMedium, maxLines = 1, color = if (off) muted else MaterialTheme.colorScheme.onSurface)
            val detail = when {
                off -> stringResource(R.string.bedtime_off)
                changed -> "${rangeText(times)} · ${formatDurationShort(context, sleepDuration(times))} · ${stringResource(R.string.bedtime_changed)}"
                else -> rangeText(times)
            }
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (changed && !off) MaterialTheme.colorScheme.primary else muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        NightToggle(Icons.Outlined.Bedtime, stringResource(R.string.bedtime_night_bed), setting.bedOn, onBed)
        NightToggle(Icons.Outlined.Alarm, stringResource(R.string.bedtime_night_alarm), setting.alarmOn, onAlarm)
    }
}

@Composable
private fun NightToggle(icon: ImageVector, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FilledIconToggleButton(
        checked = checked,
        onCheckedChange = onChange,
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        modifier = Modifier.padding(start = 4.dp),
    ) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.let { Spacer(Modifier.width(12.dp)); it() }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, checked: Boolean, value: String? = null, onChange: (Boolean) -> Unit) {
    SettingRow(icon, title, value, trailing = { Switch(checked = checked, onCheckedChange = onChange) }) { onChange(!checked) }
}

@Composable
private fun RemindersRows(c: BedtimeConfig, onFirst: (Int?) -> Unit, onSecond: (Int?) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(0) }
    SettingRow(Icons.Outlined.NotificationsActive, stringResource(R.string.bedtime_reminder_first), reminderText(c.reminder1Minutes)) { picking = 1 }
    SettingRow(Icons.Outlined.NotificationsActive, stringResource(R.string.bedtime_reminder_second), reminderText(c.reminder2Minutes)) { picking = 2 }
    if (picking != 0) {
        ChoiceDialog(
            title = stringResource(if (picking == 1) R.string.bedtime_reminder_first else R.string.bedtime_reminder_second),
            choices = listOf<Int?>(null) + REMINDER_CHOICES,
            current = if (picking == 1) c.reminder1Minutes else c.reminder2Minutes,
            label = { reminderText(it) },
            onDismiss = { picking = 0 },
            onPick = { m -> if (picking == 1) onFirst(m) else onSecond(m); picking = 0 },
        )
    }
}

@Composable
private fun reminderText(minutes: Int?): String =
    if (minutes == null) stringResource(R.string.bedtime_off)
    else stringResource(R.string.bedtime_before, formatDurationShort(LocalContext.current, Duration.ofMinutes(minutes.toLong())))

/** When the mode starts: at bed time, or "1 hr before" like the reminders. */
@Composable
private fun modeLeadText(minutes: Int): String =
    if (minutes == 0) stringResource(R.string.bedtime_mode_at_bedtime) else reminderText(minutes)

/** A single-choice list of minute values, as used by the reminders and the start of the mode. */
@Composable
private fun <T> ChoiceDialog(
    title: String,
    choices: List<T>,
    current: T,
    label: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                choices.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected = m == current, role = Role.RadioButton) { onPick(m) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = m == current, onClick = null, modifier = Modifier.padding(end = 16.dp))
                        Text(label(m), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun DndRows(
    c: BedtimeConfig,
    access: Boolean,
    ruleId: String?,
    onDnd: (Boolean) -> Unit,
    onLead: (Int) -> Unit,
    onEffects: (DisplayEffects) -> Unit,
) {
    val context = LocalContext.current
    val lead = if (c.dnd) c.modeLeadMinutes else 0
    val hint = if (lead > 0) {
        stringResource(R.string.bedtime_dnd_hint_lead, formatDurationShort(context, Duration.ofMinutes(lead.toLong())))
    } else {
        stringResource(R.string.bedtime_dnd_hint)
    }
    SwitchRow(Icons.Outlined.DoNotDisturbOn, stringResource(R.string.bedtime_dnd), c.dnd, hint, onDnd)
    if (!c.dnd) return
    var pickingLead by rememberSaveable { mutableStateOf(false) }
    SettingRow(Icons.Outlined.Schedule, stringResource(R.string.bedtime_mode_starts), modeLeadText(c.modeLeadMinutes)) { pickingLead = true }
    if (pickingLead) {
        ChoiceDialog(
            title = stringResource(R.string.bedtime_mode_starts),
            choices = MODE_LEAD_CHOICES,
            current = c.modeLeadMinutes,
            label = { modeLeadText(it) },
            onDismiss = { pickingLead = false },
            onPick = { m -> onLead(m); pickingLead = false },
        )
    }
    if (!access) {
        Column(Modifier.padding(start = 60.dp, end = 20.dp, bottom = 16.dp)) {
            Text(stringResource(R.string.bedtime_dnd_no_access), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(
                onClick = { context.startActivitySafely(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
                modifier = Modifier.padding(top = 8.dp),
            ) { Text(stringResource(R.string.bedtime_dnd_grant)) }
        }
    } else {
        val modeSettings = remember(ruleId) { ruleId?.let { modeSettingsIntent(context, it) } }
        if (modeSettings != null) {
            FilledTonalButton(
                onClick = { context.startActivitySafely(modeSettings) },
                modifier = Modifier.padding(start = 60.dp, bottom = 12.dp),
            ) { Text(stringResource(R.string.bedtime_mode_settings)) }
        }
    }
    // Display effects are part of the zen rule's device effects, which exist from Android 15 on.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        val e = c.effects
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest)
        Text(
            stringResource(R.string.bedtime_effects),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
        )
        SwitchRow(Icons.Outlined.InvertColors, stringResource(R.string.bedtime_effect_grayscale), e.grayscale) { onEffects(e.copy(grayscale = it)) }
        SwitchRow(Icons.Outlined.Wallpaper, stringResource(R.string.bedtime_effect_dim), e.dimWallpaper) { onEffects(e.copy(dimWallpaper = it)) }
        SwitchRow(Icons.Outlined.DarkMode, stringResource(R.string.bedtime_effect_dark), e.darkTheme) { onEffects(e.copy(darkTheme = it)) }
        SwitchRow(Icons.Outlined.Smartphone, stringResource(R.string.bedtime_effect_aod), e.aodOff) { onEffects(e.copy(aodOff = it)) }
    }
}

/** The system's settings screen of our zen rule, or null where the system has none. */
private fun modeSettingsIntent(context: Context, ruleId: String): Intent? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val intent = Intent(Settings.ACTION_AUTOMATIC_ZEN_RULE_SETTINGS).putExtra(Settings.EXTRA_AUTOMATIC_ZEN_RULE_ID, ruleId)
    return intent.takeIf { it.resolveActivity(context.packageManager) != null }
}

private fun Context.startActivitySafely(intent: Intent) {
    runCatching { startActivity(intent) }
}

@Composable
private fun WakeAlarmRows(
    a: AlarmEntity,
    c: BedtimeConfig,
    now: ZonedDateTime,
    onEnabled: (Boolean) -> Unit,
    onSound: (String?) -> Unit,
    onVibrate: (Boolean) -> Unit,
    onSnooze: (Int) -> Unit,
    onDaysOff: (Boolean) -> Unit,
    onSunrise: (Boolean) -> Unit,
    onSunriseMinutes: (Int) -> Unit,
) {
    val context = LocalContext.current
    var snoozeDialog by remember { mutableStateOf(false) }
    var sunriseDialog by rememberSaveable { mutableStateOf(false) }
    val pickRingtone = rememberRingtonePicker(onSound)
    SwitchRow(Icons.Outlined.WbSunny, stringResource(R.string.bedtime_alarm), a.enabled, nextWakeText(c, now), onEnabled)
    SettingRow(Icons.Outlined.MusicNote, stringResource(R.string.sound), ringtoneTitle(context, a.ringtoneUri)) { pickRingtone(a.ringtoneUri) }
    SwitchRow(Icons.Outlined.Vibration, stringResource(R.string.vibrate), a.vibrate, onChange = onVibrate)
    SettingRow(Icons.Outlined.Snooze, stringResource(R.string.snooze_interval), pluralStringResource(R.plurals.minutes, a.snoozeMinutes, a.snoozeMinutes)) {
        snoozeDialog = true
    }
    if (snoozeDialog) SnoozeDialog(a.snoozeMinutes, onDismiss = { snoozeDialog = false }) { snoozeDialog = false; onSnooze(it) }
    SwitchRow(Icons.Outlined.BeachAccess, stringResource(R.string.ring_on_days_off), a.ringOnDaysOff, onChange = onDaysOff)
    SwitchRow(Icons.Outlined.WbTwilight, stringResource(R.string.bedtime_sunrise), c.sunrise, stringResource(R.string.bedtime_sunrise_desc), onSunrise)
    if (c.sunrise) {
        SettingRow(Icons.Outlined.Schedule, stringResource(R.string.bedtime_mode_starts), reminderText(c.sunriseMinutes)) { sunriseDialog = true }
    }
    if (sunriseDialog) {
        ChoiceDialog(
            title = stringResource(R.string.bedtime_sunrise),
            choices = SUNRISE_CHOICES,
            current = c.sunriseMinutes,
            label = { reminderText(it) },
            onDismiss = { sunriseDialog = false },
            onPick = { sunriseDialog = false; onSunriseMinutes(it) },
        )
    }
}

/** The mood question after the alarm, and deleting its answers after a confirm. */
@Composable
private fun MoodRows(c: BedtimeConfig, onAskMood: (Boolean) -> Unit, onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    SwitchRow(Icons.Outlined.SentimentSatisfied, stringResource(R.string.bedtime_ask_mood), c.askMood, stringResource(R.string.bedtime_ask_mood_desc), onAskMood)
    SettingRow(Icons.Outlined.DeleteOutline, stringResource(R.string.mood_delete)) { confirm = true }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(stringResource(R.string.mood_delete_confirm)) },
            confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** "Tomorrow, 07:00" for the next wake-up, or that none is planned. */
@Composable
internal fun nextWakeText(c: BedtimeConfig, now: ZonedDateTime): String {
    val context = LocalContext.current
    val wake = c.cardInfo(now).wake ?: return stringResource(R.string.bedtime_no_wake)
    return "${wakeDayText(context, wake, now)}, ${formatClock(context, wake.hour, wake.minute)}"
}

/** "Today", "Tomorrow", the weekday of [wake], or its date from a week on. */
internal fun wakeDayText(context: Context, wake: ZonedDateTime, now: ZonedDateTime): String = when (wake.toLocalDate()) {
    now.toLocalDate() -> context.getString(R.string.today)
    now.toLocalDate().plusDays(1) -> context.getString(R.string.tomorrow)
    else ->
        if (wake.toLocalDate() >= now.toLocalDate().plusDays(7)) formatDayDate(wake.toLocalDate())
        else wake.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PauseRows(c: BedtimeConfig, today: LocalDate, onPause: (LocalDate?) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val paused = c.activePause(today)
    if (paused != null) {
        SettingRow(
            Icons.Outlined.EventBusy,
            stringResource(R.string.bedtime_paused_until, formatDayDate(paused)),
            trailing = { TextButton(onClick = { onPause(null) }) { Text(stringResource(R.string.bedtime_end_pause)) } },
        ) { picking = true }
    } else {
        SettingRow(Icons.Outlined.EventBusy, stringResource(R.string.bedtime_pause_until), stringResource(R.string.bedtime_pause_hint)) { picking = true }
    }
    if (!picking) return
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (paused ?: today.plusDays(7)).toUtcMillis(),
        selectableDates = remember(today) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    isSelectablePauseDate(LocalDate.ofEpochDay(Math.floorDiv(utcTimeMillis, 86_400_000L)), today)
                override fun isSelectableYear(year: Int) = year >= today.year
            }
        },
    )
    DatePickerDialog(
        onDismissRequest = { picking = false },
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = {
                    picking = false
                    state.selectedDateMillis?.let { onPause(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) }
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(
            state = state,
            title = {
                Text(
                    stringResource(R.string.bedtime_pause_pick),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                )
            },
        )
    }
}

private fun LocalDate.toUtcMillis(): Long = atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toEpochMilli()
