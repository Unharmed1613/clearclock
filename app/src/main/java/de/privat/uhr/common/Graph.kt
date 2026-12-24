package de.privat.uhr.common

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import de.privat.uhr.alarm.data.AlarmRepository
import de.privat.uhr.alarm.data.AppDatabase
import de.privat.uhr.alarm.data.DaysOffRepository
import de.privat.uhr.bedtime.AndroidBedtimeEventScheduler
import de.privat.uhr.bedtime.BedtimeDnd
import de.privat.uhr.bedtime.BedtimeEngine
import de.privat.uhr.bedtime.BedtimeRepository
import de.privat.uhr.bedtime.BedtimeTileService
import de.privat.uhr.bedtime.DataStoreWrittenEffects
import de.privat.uhr.bedtime.MoodRepository
import de.privat.uhr.core.alarm.DaysOff
import de.privat.uhr.core.bedtime.nextWake
import de.privat.uhr.alarm.schedule.AndroidAlarmScheduler
import de.privat.uhr.stopwatch.StopwatchRepository
import de.privat.uhr.timer.AndroidTimerEffects
import de.privat.uhr.timer.TimerRepository
import de.privat.uhr.timer.LegacyTimer
import de.privat.uhr.worldclock.WorldClockRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.time.LocalDate
import java.time.ZonedDateTime

/** Minimaler Service-Locator (Spec: keine DI-Bibliothek). */
object Graph {
    lateinit var app: Context
        private set

    fun init(context: Context) {
        app = context.applicationContext
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Geräteschutz-Speicher: auch vor dem ersten Entsperren nach einem Neustart lesbar (Direct Boot),
     * damit Wecker nach einem nächtlichen Update-Neustart trotzdem klingeln.
     */
    val storage: Context by lazy {
        app.createDeviceProtectedStorageContext().also { de ->
            // Einmalige Übernahme aus dem bisherigen (erst nach Entsperren lesbaren) Speicher.
            runCatching { de.moveDatabaseFrom(app, AppDatabase.NAME) }
            runCatching {
                val old = File(app.filesDir, PREFS_FILE)
                val new = File(de.filesDir, PREFS_FILE)
                // renameTo scheitert zwischen CE- und DE-Speicher (verschiedene Verschlüsselung) → kopieren.
                if (old.exists() && !new.exists()) { old.copyTo(new); old.delete() }
            }
        }
    }
    val prefs: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(scope = scope) { File(storage.filesDir, PREFS_FILE) }
    }
    val db by lazy { AppDatabase.create(storage) }
    val alarmScheduler by lazy { AndroidAlarmScheduler(app) }
    val timer by lazy { TimerRepository(db.timerDao(), AndroidTimerEffects(app)) }
    val bedtime: BedtimeRepository by lazy { BedtimeRepository(db.bedtimeDao(), wakeDaysOff = { if (alarms.bedtimeAlarm()?.ringOnDaysOff == true) DaysOff.NONE else daysOff.load() }) }
    /** A change moves the repeating alarms, then the bedtime alarm and its sunrise. */
    val daysOff: DaysOffRepository by lazy {
        DaysOffRepository(db.daysOffDao(), onChanged = { alarms.refreshRepeatingAlarms(); bedtimeEngine.sync() }) { LocalDate.now() }
    }
    /** Mood answers after the bedtime alarm, kept for seven days. */
    val mood by lazy { MoodRepository(db.moodDao()) { ZonedDateTime.now() } }
    val stopwatch by lazy { StopwatchRepository(app) }
    val worldClock by lazy { WorldClockRepository(prefs) }
    private const val PREFS_FILE = "datastore/prefs.preferences_pb"
    val alarms: AlarmRepository by lazy {
        AlarmRepository(
            db.alarmDao(), alarmScheduler,
            bedtimeWake = { now -> (bedtime.config.value ?: bedtime.load()).nextWake(now) },
            daysOff = { daysOff.load() },
        ) { ZonedDateTime.now() }
    }
    /** The app's Do Not Disturb mode; the bedtime tab reads its access state. */
    val bedtimeDnd by lazy { BedtimeDnd.create(app, bedtime, DataStoreWrittenEffects(prefs)) }
    val bedtimeEngine: BedtimeEngine by lazy {
        BedtimeEngine(
            bedtime, alarms, bedtimeDnd, AndroidBedtimeEventScheduler(app),
            onSynced = {
                // Can throw on some devices; the tile then refreshes the next time it is shown.
                try {
                    TileService.requestListeningState(app, ComponentName(app, BedtimeTileService::class.java))
                } catch (_: Exception) {
                }
            },
        ) { ZonedDateTime.now() }
    }

    /** Einmalig: den früheren Einzel-Timer aus dem DataStore in die Timer-Tabelle übernehmen. */
    suspend fun importLegacyTimer() = LegacyTimer.takeOver(app, prefs, timer)
}
