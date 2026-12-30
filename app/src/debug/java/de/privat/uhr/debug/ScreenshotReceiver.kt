package de.privat.uhr.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.ring.RingService
import de.privat.uhr.common.Graph
import de.privat.uhr.core.bedtime.NightTimes
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Debug builds only: sample data for the Play Store screenshots, sent from adb.
 * Only the shell may send it (DUMP permission in the debug manifest). Run `pm clear` on the debug app afterwards.
 *
 *   am broadcast -n eu.clearclock.app.debug/de.privat.uhr.debug.ScreenshotReceiver -a seed --es lang de-DE
 *   am broadcast -n ... -a ring      (rings the first alarm with a silent sound)
 *   am broadcast -n ... -a ring_bedtime      (turns bedtime on and rings its alarm, which asks for the mood)
 *   am broadcast -n ... -a dismiss
 */
class ScreenshotReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Graph.init(context)
        val pending = goAsync()
        Graph.scope.launch {
            try {
                when (intent.action) {
                    "seed" -> seed(SAMPLES[intent.getStringExtra("lang")] ?: SAMPLES.getValue("en-US"))
                    "ring" -> ring(context)
                    "ring_bedtime" -> ringBedtime(context)
                    "dismiss" -> RingService.send(context, RingService.ACTION_DISMISS)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun seed(s: Sample) {
        val weekdays = 0b0011111
        val alarms = listOf(
            AlarmEntity(hour = 6, minute = 30, days = weekdays, label = s.work),
            AlarmEntity(hour = 7, minute = 15, days = 0b0001010, label = s.jogging, enabled = false),
            AlarmEntity(hour = 9, minute = 0, days = 0b1100000, label = s.sleepIn),
            AlarmEntity(hour = 18, minute = 0, days = 0b0001001, label = s.training),
        )
        alarms.forEach { Graph.alarms.upsert(it) }

        listOf("America/New_York", "Europe/London", "Asia/Tokyo", "Australia/Sydney").forEach { Graph.worldClock.add(it) }

        Graph.timer.add(12 * MINUTE, s.pasta)
        Graph.timer.add(4 * MINUTE, s.tea)

        // A running stopwatch at about 4:37 with three laps of different length.
        val now = SystemClock.elapsedRealtime()
        Graph.prefs.edit { p ->
            p[longPreferencesKey("sw_started")] = now - 277_420
            p[longPreferencesKey("sw_accumulated")] = 0L
            p[stringPreferencesKey("sw_laps")] = listOf(71_350L, 146_080L, 214_910L).joinToString(",")
        }

        Graph.bedtimeEngine.change {
            it.copy(enabled = true, default = NightTimes(LocalTime.of(23, 0), LocalTime.of(7, 0)), sunrise = true)
        }
    }

    /** Rings the work alarm without sound or vibration. */
    private suspend fun ring(context: Context) {
        val a = Graph.alarms.getAll().first { it.kind == AlarmEntity.KIND_NORMAL }
        Graph.alarms.upsert(a.copy(ringtoneUri = "android.resource://${context.packageName}/raw/silence", vibrate = false))
        RingService.startAlarm(context, a.id)
    }

    /** Rings the bedtime alarm without sound or vibration. */
    private suspend fun ringBedtime(context: Context) {
        Graph.bedtimeEngine.change { it.copy(enabled = true, askMood = true) }
        val a = Graph.alarms.getAll().first { it.kind == AlarmEntity.KIND_BEDTIME }
        Graph.alarms.upsert(a.copy(ringtoneUri = "android.resource://${context.packageName}/raw/silence", vibrate = false))
        RingService.startAlarm(context, a.id)
    }

    private class Sample(
        val work: String, val jogging: String, val sleepIn: String, val training: String,
        val pasta: String, val tea: String,
    )

    private companion object {
        const val MINUTE = 60_000L

        /** Keyed by the Play Store language folder. */
        val SAMPLES = mapOf(
            "en-US" to Sample("Work", "Jogging", "Sleep in", "Training", "Pasta", "Tea"),
            "de-DE" to Sample("Arbeit", "Joggen", "Ausschlafen", "Training", "Nudeln", "Tee"),
            "es-ES" to Sample("Trabajo", "Correr", "Dormir más", "Entreno", "Pasta", "Té"),
            "fr-FR" to Sample("Travail", "Jogging", "Grasse matinée", "Sport", "Pâtes", "Thé"),
            "it-IT" to Sample("Lavoro", "Corsa", "Dormire", "Allenamento", "Pasta", "Tè"),
            "nl-NL" to Sample("Werk", "Hardlopen", "Uitslapen", "Training", "Pasta", "Thee"),
            "pl-PL" to Sample("Praca", "Bieganie", "Wysypianie", "Trening", "Makaron", "Herbata"),
            "pt-BR" to Sample("Trabalho", "Corrida", "Dormir até tarde", "Treino", "Macarrão", "Chá"),
            "ru-RU" to Sample("Работа", "Пробежка", "Выспаться", "Тренировка", "Паста", "Чай"),
            "uk" to Sample("Робота", "Пробіжка", "Виспатися", "Тренування", "Паста", "Чай"),
            "ar" to Sample("العمل", "الجري", "نوم إضافي", "تمرين", "معكرونة", "شاي"),
            "hi-IN" to Sample("काम", "जॉगिंग", "देर तक सोना", "ट्रेनिंग", "पास्ता", "चाय"),
            "id" to Sample("Kerja", "Lari pagi", "Bangun siang", "Latihan", "Pasta", "Teh"),
            "zh-CN" to Sample("上班", "跑步", "睡懒觉", "训练", "煮面", "泡茶"),
            "zh-TW" to Sample("上班", "跑步", "睡懶覺", "訓練", "煮麵", "泡茶"),
            "sl" to Sample("Služba", "Tek", "Dolgo spanje", "Trening", "Testenine", "Čaj"),
            "tr-TR" to Sample("İş", "Koşu", "Geç kalk", "Antrenman", "Makarna", "Çay"),
        )
    }
}
