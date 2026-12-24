package de.privat.uhr.alarm.ring

import de.privat.uhr.core.format.withLocalDigits
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import de.privat.uhr.R
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.common.Graph
import de.privat.uhr.timer.TimerSound
import de.privat.uhr.common.Notifications
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatClockMillis
import de.privat.uhr.timer.TimerReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Foreground-Service, solange etwas klingelt (Wecker oder abgelaufener Timer).
 * Zeigt eine Benachrichtigung mit Full-Screen-Intent auf [RingActivity].
 */
class RingService : Service() {
    private lateinit var ringer: Ringer
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { onTimeout() }

    override fun onCreate() {
        super.onCreate()
        ringer = Ringer(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Jeder Klingel-Vorgang bekommt eine Sitzungsnummer. Asynchrone Arbeit (DB lesen, Schlummern, Beenden)
     * wirkt nur, wenn ihre Sitzung noch die aktuelle ist – so kann ein zweiter Wecker in derselben Minute
     * oder ein spätes „Beenden“ nicht den falschen Vorgang stoppen. Alle Zustandswechsel laufen auf dem Main-Thread.
     */
    private var session = 0

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ALARM -> {
                val id = intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1)
                val s = ++session
                // Sofort sichtbar machen (Vordergrund-Pflicht, RingActivity braucht einen Wert), Details danach.
                val placeholder = RingInfo(RingInfo.Kind.ALARM, id, getString(R.string.tab_alarm), "", 0)
                current.value = placeholder
                goForeground(placeholder)
                Graph.scope.launch { startAlarm(id, s) }
            }
            ACTION_TIMER -> {
                val id = intent.getLongExtra(TimerReceiver.EXTRA_ID, -1)
                val now = current.value
                if (now?.kind == RingInfo.Kind.TIMER) {
                    // Ein weiterer Timer läuft ab, während schon einer klingelt: dazunehmen, weiterklingeln.
                    if (id !in now.timerIds) updateTimers(now.timerIds + id)
                } else {
                    val s = ++session
                    val info = RingInfo(RingInfo.Kind.TIMER, -1, getString(R.string.timer_done), getString(R.string.timer_done), 0, listOf(id))
                    current.value = info
                    goForeground(info)
                    updateTimers(info.timerIds)
                    Graph.scope.launch {
                        val uri = runCatching { TimerSound.get() }.getOrNull()?.let(Uri::parse)
                        // Zwischenzeit: weitere Timer können dazugekommen sein → aktuellen Stand klingeln lassen.
                        inSession(s) { current.value?.let { startRinging(it, uri, vibrate = true) } }
                    }
                }
            }
            ACTION_TIMER_STOPPED -> {
                val id = intent.getLongExtra(TimerReceiver.EXTRA_ID, -1)
                val now = current.value
                if (now?.kind == RingInfo.Kind.TIMER && id in now.timerIds) {
                    val left = now.timerIds - id
                    if (left.isEmpty()) finishRinging() else updateTimers(left)
                } else if (now == null) {
                    stopSelf()
                }
            }
            ACTION_SNOOZE -> act { info, s -> snooze(info.alarmId, s) }
            ACTION_DISMISS -> act { info, s -> dismiss(info, s) }
            ACTION_STOP_SILENT -> finishRinging()
            else -> if (current.value == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun act(block: suspend (RingInfo, Int) -> Unit) {
        val info = current.value ?: return finishRinging()
        val s = session
        Graph.scope.launch { block(info, s) }
    }

    /** Klingelnde Timer setzen und ihre Namen nachladen (Titel z. B. „Pizza, Eier“). */
    private fun updateTimers(ids: List<Long>) {
        val s = session
        current.value = current.value?.copy(timerIds = ids)
        Graph.scope.launch {
            val title = TimerRingHooks.title(this@RingService, ids).ifBlank { getString(R.string.timer_done) }
            inSession(s) {
                val info = current.value ?: return@inSession
                if (info.timerIds == ids) current.value = info.copy(title = title).also(::notify)
            }
        }
    }

    private fun inSession(s: Int, block: () -> Unit) = handler.post { if (s == session) block() }

    private suspend fun startAlarm(id: Long, s: Int) {
        val a = Graph.alarms.get(id)
        if (a == null || !a.enabled) {
            inSession(s) { finishRinging() }
            return
        }
        // Schon beim Auslösen weiterplanen (einmalig → aus, wiederholend → nächster Termin).
        // So bleibt der Wecker korrekt geplant, egal ob danach geschlummert, beendet oder überklingelt wird.
        // The bedtime row is moved to the next wake by onRang, so take the instant ringing now before that.
        val dueAt = if (a.kind == AlarmEntity.KIND_BEDTIME) a.lastScheduledAt else null
        // Planning the next ring must never keep the due one from ringing.
        try {
            Graph.alarms.onRang(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "planning after alarm $id failed; ringing anyway", e)
        }
        AlarmNotifications.cancelSnoozed(this, id)
        val info = RingInfo(
            kind = RingInfo.Kind.ALARM,
            alarmId = id,
            title = if (a.kind == AlarmEntity.KIND_BEDTIME) getString(R.string.tab_bedtime) else a.label.ifBlank { getString(R.string.tab_alarm) },
            // A late ring still names the alarm's own time, only a snooze has a time of its own.
            timeText = if (dueAt != null && a.snoozedUntil != null) formatClockMillis(this, dueAt) else formatClock(this, a.hour, a.minute),
            snoozeMinutes = a.snoozeMinutes,
            dueAtMillis = dueAt,
            askMood = a.kind == AlarmEntity.KIND_BEDTIME && askMood(),
        )
        inSession(s) { startRinging(info, a.ringtoneUri?.let(Uri::parse), a.vibrate) }
        // The next morning's sunrise depends on the moved row; never awaited, ringing does not wait for it.
        if (a.kind == AlarmEntity.KIND_BEDTIME) syncBedtimeLater()
    }

    /** A failing read only drops the question, never the ringing. */
    private suspend fun askMood(): Boolean = try {
        Graph.bedtime.load().askMood
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "reading the mood setting failed", e)
        false
    }

    private fun syncBedtimeLater() {
        Graph.scope.launch { Graph.bedtimeEngine.sync() }
    }

    private fun startRinging(info: RingInfo, uri: Uri?, vibrate: Boolean) {
        current.value = info
        ringer.start(uri, vibrate)
        notify(info)
        RingWakeLock.release()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, AUTO_SILENCE_MS)
        // Wird auf HyperOS als Hintergrundstart blockiert; der Full-Screen-Intent ist der eigentliche Weg.
        runCatching { startActivity(RingActivity.intent(this)) }
    }

    private suspend fun snooze(id: Long, s: Int) {
        Graph.alarms.snooze(id)
        // A snoozing bedtime alarm has no sunrise; the sync drops it (and plans it again once ringing is over).
        if (Graph.alarms.get(id)?.kind == AlarmEntity.KIND_BEDTIME) syncBedtimeLater()
        Graph.alarms.get(id)?.let { AlarmNotifications.showSnoozed(this, it) }
        inSession(s) { finishRinging() }
    }

    private suspend fun dismiss(info: RingInfo, s: Int) {
        // Wecker wurde schon beim Auslösen weitergeplant; der Timer muss seinen Zustand noch aufräumen.
        if (info.kind == RingInfo.Kind.TIMER) TimerRingHooks.onStop(info.timerIds)
        inSession(s) { finishRinging() }
        // Also when dismissed from the notification, where no ring screen asks. Never in the way of stopping the sound.
        if (info.askMood) runCatching { MoodNotification.show(this, LocalDate.now()) }
    }

    private fun onTimeout() {
        val info = current.value ?: return
        if (info.kind == RingInfo.Kind.ALARM) {
            Graph.scope.launch {
                Graph.alarms.get(info.alarmId)?.let { AlarmNotifications.showMissed(this@RingService, it, info.timeText) }
            }
        }
        finishRinging()
    }

    private fun finishRinging() {
        handler.removeCallbacks(timeout)
        ringer.stop()
        RingWakeLock.release()
        current.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        ringer.stop()
        current.value = null
        super.onDestroy()
    }

    private fun goForeground(info: RingInfo) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, Notifications.ID_RING, build(info), type)
    }

    private fun notify(info: RingInfo) {
        getSystemService(android.app.NotificationManager::class.java).notify(Notifications.ID_RING, build(info))
    }

    private fun build(info: RingInfo): Notification {
        val full = PendingIntent.getActivity(this, 0, RingActivity.intent(this), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = NotificationCompat.Builder(this, Notifications.CH_RING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(info.title)
            .setContentText(info.timeText.ifBlank { null })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
        when (info.kind) {
            RingInfo.Kind.ALARM -> {
                if (info.snoozeMinutes > 0) b.addAction(0, getString(R.string.snooze), action(ACTION_SNOOZE))
                b.addAction(0, getString(R.string.dismiss), action(ACTION_DISMISS))
            }
            RingInfo.Kind.TIMER -> {
                b.addAction(0, getString(R.string.plus_one_minute).withLocalDigits(), TimerRingHooks.plusMinuteIntent(this))
                b.addAction(0, getString(R.string.stop), action(ACTION_DISMISS))
            }
        }
        return b.build()
    }

    private fun action(a: String) = PendingIntent.getService(
        this, a.hashCode(), Intent(this, RingService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ACTION_ALARM = "de.privat.uhr.action.RING_ALARM"
        const val ACTION_TIMER = "de.privat.uhr.action.RING_TIMER"
        const val ACTION_SNOOZE = "de.privat.uhr.action.SNOOZE"
        const val ACTION_DISMISS = "de.privat.uhr.action.DISMISS"
        const val AUTO_SILENCE_MS = 10 * 60_000L
        private const val TAG = "RingService"

        private val current = MutableStateFlow<RingInfo?>(null)
        val ringing: StateFlow<RingInfo?> get() = current

        fun startAlarm(context: Context, id: Long) = ContextCompat.startForegroundService(
            context, Intent(context, RingService::class.java).setAction(ACTION_ALARM).putExtra(AlarmReceiver.EXTRA_ID, id),
        )

        fun startTimer(context: Context, id: Long) = ContextCompat.startForegroundService(
            context, Intent(context, RingService::class.java).setAction(ACTION_TIMER).putExtra(TimerReceiver.EXTRA_ID, id),
        )

        fun send(context: Context, action: String) =
            context.startService(Intent(context, RingService::class.java).setAction(action))

        /** Timer [id] klingelt nicht mehr (+1:00, gelöscht, pausiert) – ggf. aus dem Klingeln nehmen. */
        fun timerStopped(context: Context, id: Long) {
            val now = current.value
            // Nur senden, wenn der Service wirklich für diesen Timer klingelt (sonst Hintergrund-Start).
            if (now?.kind == RingInfo.Kind.TIMER && id in now.timerIds) {
                context.startService(
                    Intent(context, RingService::class.java).setAction(ACTION_TIMER_STOPPED).putExtra(TimerReceiver.EXTRA_ID, id),
                )
            }
        }
        const val ACTION_TIMER_STOPPED = "de.privat.uhr.action.TIMER_STOPPED"
        const val ACTION_STOP_SILENT = "de.privat.uhr.action.STOP_SILENT"
    }
}
