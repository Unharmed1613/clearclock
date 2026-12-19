package de.privat.uhr.alarm.ring

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.privat.uhr.common.Graph
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.privat.uhr.ui.theme.UhrTheme
import java.time.LocalDate

/** Vollbild über dem Sperrbildschirm, solange [RingService] klingelt, danach für die Frage nach der Stimmung. */
class RingActivity : ComponentActivity() {
    /** The morning the mood question on this screen is about; null = no question. */
    private var moodDay by mutableStateOf<LocalDate?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        moodDay = if (savedInstanceState != null) savedInstanceState.moodDay() else intent.extras?.moodDay()
        setContent {
            UhrTheme {
                val info by RingService.ringing.collectAsStateWithLifecycle()
                // The ring dismissed here; it lasts a moment longer until the service has stopped.
                var dismissed by remember { mutableStateOf<RingInfo?>(null) }
                val day = moodDay
                val asking = day != null && (info == null || info == dismissed)
                LaunchedEffect(info, day) {
                    // Something new rings: it always comes first. The question stays in the notifications.
                    if (info != null && info != dismissed) moodDay = null
                    // Schließen erst, wenn wirklich nichts (mehr) klingelt – nicht bei einem kurzen Null beim Start.
                    if (info == null && day == null) finish()
                }
                // Only ringing keeps the screen on; a phone put down with the question open goes dark by itself.
                LaunchedEffect(asking) {
                    if (asking) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                if (asking) {
                    MoodScreen(
                        onAnswer = { v ->
                            Graph.scope.launch { runCatching { Graph.mood.answer(v, day) } }
                            closeQuestion()
                        },
                        onSkip = { closeQuestion() },
                    )
                } else {
                    info?.let {
                        RingScreen(
                            info = it,
                            onSnooze = { RingService.send(this, RingService.ACTION_SNOOZE) },
                            onDismiss = {
                                // Ask first, then stop: the sound stops at once, the screen stays for the question.
                                if (it.askMood) {
                                    dismissed = it
                                    moodDay = LocalDate.now()
                                }
                                RingService.send(this, RingService.ACTION_DISMISS)
                            },
                            onPlusMinute = { TimerRingHooks.plusMinuteIntent(this).send() },
                        )
                    }
                }
            }
        }
    }

    /** From the notification while this screen is still open behind something else. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.extras?.moodDay()?.let { moodDay = it }
    }

    /** The question survives a rebuild of the screen, such as the dark theme ending with the bedtime mode. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        moodDay?.let { outState.putLong(EXTRA_MOOD_DAY, it.toEpochDay()) }
    }

    private fun closeQuestion() {
        MoodNotification.cancel(this)
        finish()
    }

    private fun Bundle.moodDay(): LocalDate? =
        if (containsKey(EXTRA_MOOD_DAY)) LocalDate.ofEpochDay(getLong(EXTRA_MOOD_DAY)) else null

    companion object {
        private const val EXTRA_MOOD_DAY = "mood_day"

        /** Opens the mood question for the morning of [day]. */
        fun moodIntent(context: Context, day: LocalDate) = intent(context).putExtra(EXTRA_MOOD_DAY, day.toEpochDay())

        fun intent(context: Context) = Intent(context, RingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
