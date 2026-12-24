package de.privat.uhr.bedtime.ui

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.ring.AlarmNotifications
import de.privat.uhr.bedtime.BedtimeDnd
import de.privat.uhr.bedtime.BedtimeEngine
import de.privat.uhr.bedtime.BedtimeRepository
import de.privat.uhr.alarm.ring.MoodNotification
import de.privat.uhr.common.Graph
import de.privat.uhr.core.bedtime.BedtimeConfig
import de.privat.uhr.core.bedtime.DisplayEffects
import de.privat.uhr.core.bedtime.NightSetting
import de.privat.uhr.core.bedtime.NightTimes
import de.privat.uhr.core.bedtime.WeekReview
import de.privat.uhr.core.bedtime.ownTimes
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate

class BedtimeViewModel(
    private val repo: BedtimeRepository = Graph.bedtime,
    private val engine: BedtimeEngine = Graph.bedtimeEngine,
    private val alarms: AlarmRepository = Graph.alarms,
    private val dnd: BedtimeDnd = Graph.bedtimeDnd,
) : ViewModel() {
    /** Null until loaded. */
    val config: StateFlow<BedtimeConfig?> = repo.config

    /** The mood answers of the last seven mornings; null until loaded. */
    val week: StateFlow<WeekReview?> = Graph.mood.week()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The bedtime wake-up alarm row; the alarm tab's card reads the same row. */
    val alarm: StateFlow<AlarmEntity?> = alarms.alarms
        .map { list -> list.firstOrNull { it.kind == AlarmEntity.KIND_BEDTIME } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _dndAccess = MutableStateFlow(dnd.hasAccess())
    val dndAccess: StateFlow<Boolean> = _dndAccess

    /** Id of the zen rule; it exists once bedtime and its mode are on and access is granted. */
    private val _ruleId = MutableStateFlow<String?>(null)
    val ruleId: StateFlow<String?> = _ruleId

    init {
        viewModelScope.launch { if (repo.config.value == null) repo.load() }
        refresh()
    }

    /** Access is granted in the system settings, and the sync then creates the rule: re-read both. */
    fun refresh() {
        val access = dnd.hasAccess()
        _dndAccess.value = access
        viewModelScope.launch {
            // Back from granting access: sync now (idempotent) so the rule and "Mode settings" show up at once.
            val modeOn = repo.config.value?.let { it.enabled && it.dnd } == true
            if (access && modeOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && repo.zenRuleId() == null) engine.sync()
            _ruleId.value = repo.zenRuleId()
        }
    }

    private fun change(block: (BedtimeConfig) -> BedtimeConfig) = viewModelScope.launch {
        engine.change(block)
        _ruleId.value = repo.zenRuleId()
    }

    /** The first switch-on stores the defaults; the engine's sync then creates the wake-up alarm row. */
    fun setEnabled(on: Boolean) = change { it.copy(enabled = on) }

    fun setDefault(times: NightTimes) = change { it.copy(default = times) }

    fun setNightTimes(evening: DayOfWeek, times: NightTimes?) = change { c ->
        val own = times?.let { ownTimes(it, c.default) }
        c.copy(nights = c.nights + (evening to (c.nights[evening] ?: NightSetting()).copy(own = own)))
    }

    fun setNightBed(evening: DayOfWeek, on: Boolean) = change { c ->
        c.copy(nights = c.nights + (evening to (c.nights[evening] ?: NightSetting()).copy(bedOn = on)))
    }

    fun setNightAlarm(evening: DayOfWeek, on: Boolean) = change { c ->
        c.copy(nights = c.nights + (evening to (c.nights[evening] ?: NightSetting()).copy(alarmOn = on)))
    }

    fun setReminder1(minutes: Int?) = change { it.copy(reminder1Minutes = minutes) }
    fun setReminder2(minutes: Int?) = change { it.copy(reminder2Minutes = minutes) }
    fun setDnd(on: Boolean) = change { it.copy(dnd = on) }

    /** Through the engine, which keeps a running mode on when the new lead would start it later. */
    fun setModeLead(minutes: Int) = viewModelScope.launch {
        engine.setModeLead(minutes)
        _ruleId.value = repo.zenRuleId()
    }
    fun setAskMood(on: Boolean) {
        // A question still waiting in the notifications goes away with the setting.
        if (!on) MoodNotification.cancel(Graph.app)
        change { it.copy(askMood = on) }
    }
    fun deleteMoods() = viewModelScope.launch { Graph.mood.deleteAll() }
    fun setSunrise(on: Boolean) = change { it.copy(sunrise = on) }
    fun setSunriseMinutes(minutes: Int) = change { it.copy(sunriseMinutes = minutes) }
    fun setEffects(effects: DisplayEffects) = change { it.copy(effects = effects) }
    fun setPause(until: LocalDate?) = change { it.copy(pauseUntil = until) }

    fun endTonight() = viewModelScope.launch { engine.endTonight() }

    fun setAlarmEnabled(on: Boolean) = viewModelScope.launch {
        val id = alarms.bedtimeAlarm()?.id ?: return@launch
        alarms.setEnabled(id, on)
        AlarmNotifications.cancelSnoozed(Graph.app, id)
        // The sunrise depends on this switch.
        engine.sync()
    }

    /** The sync reloads the days off for this alarm and moves it. */
    fun setAlarmRingsOnDaysOff(on: Boolean) = viewModelScope.launch {
        // Both or neither, also when the app closes in between.
        withContext(NonCancellable) {
            alarms.setBedtimeRingsOnDaysOff(on)
            engine.sync()
        }
    }

    fun setAlarmSound(uri: String?) = viewModelScope.launch { alarms.editBedtimeAlarm { it.copy(ringtoneUri = uri) } }
    fun setAlarmVibrate(on: Boolean) = viewModelScope.launch { alarms.editBedtimeAlarm { it.copy(vibrate = on) } }
    fun setAlarmSnooze(minutes: Int) = viewModelScope.launch { alarms.editBedtimeAlarm { it.copy(snoozeMinutes = minutes) } }
}
