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
                // Schließen erst, wenn wirklich nichts (mehr) klingelt – nicht bei einem kurzen Null beim Start.
                LaunchedEffect(info) { if (info == null) finish() }
                info?.let {
                    RingScreen(
                        info = it,
                        onSnooze = { RingService.send(this, RingService.ACTION_SNOOZE) },
                        onDismiss = { RingService.send(this, RingService.ACTION_DISMISS) },
                        onPlusMinute = { TimerRingHooks.plusMinuteIntent(this).send() },
                    )
                }
            }
        }
    }

    companion object {
        fun intent(context: Context) = Intent(context, RingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
