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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.privat.uhr.ui.theme.UhrTheme

/** Vollbild über dem Sperrbildschirm, solange [RingService] klingelt. */
class RingActivity : ComponentActivity() {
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
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            UhrTheme {
                val info by RingService.ringing.collectAsStateWithLifecycle()
                // The ring that was dismissed on this screen and now gets the mood question; null = no question.
                var moodAfter by remember { mutableStateOf<RingInfo?>(null) }
                LaunchedEffect(info) {
                    // Something new rings: it always comes first, the question is dropped.
                    if (info != null && moodAfter != null && info != moodAfter) moodAfter = null
                    // Schließen erst, wenn wirklich nichts (mehr) klingelt – nicht bei einem kurzen Null beim Start.
                    if (info == null && moodAfter == null) finish()
                }
                val asked = moodAfter
                if (asked != null && (info == null || info == asked)) {
                    // A phone put down after the alarm must not stay lit.
                    LaunchedEffect(asked) {
                        delay(MOOD_TIMEOUT_MILLIS)
                        // Never close over something that started ringing meanwhile.
                        if (RingService.ringing.value == null || RingService.ringing.value == asked) finish() else moodAfter = null
                    }
                    MoodScreen(
                        onAnswer = { v ->
                            Graph.scope.launch { runCatching { Graph.mood.answer(v) } }
                            finish()
                        },
                        onSkip = { finish() },
                    )
                } else {
                    info?.let {
                        RingScreen(
                            info = it,
                            onSnooze = { RingService.send(this, RingService.ACTION_SNOOZE) },
                            onDismiss = {
                                // Ask first, then stop: the sound stops at once, the screen stays for the question.
                                if (it.askMood) moodAfter = it
                                RingService.send(this, RingService.ACTION_DISMISS)
                            },
                            onPlusMinute = { TimerRingHooks.plusMinuteIntent(this).send() },
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val MOOD_TIMEOUT_MILLIS = 60_000L

        fun intent(context: Context) = Intent(context, RingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
