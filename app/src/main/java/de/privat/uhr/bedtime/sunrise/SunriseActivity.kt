package de.privat.uhr.bedtime.sunrise

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.privat.uhr.R
import de.privat.uhr.alarm.ring.RingService
import de.privat.uhr.common.formatClockMillis
import de.privat.uhr.core.bedtime.sunriseProgress
import de.privat.uhr.ui.theme.UhrTheme
import de.privat.uhr.ui.theme.digitsStyle
import kotlinx.coroutines.delay

/**
 * Light before the bedtime wake-up alarm: the screen slowly fills with warm colour and gets brighter. It never makes
 * a sound and never touches the alarm; it closes when anything starts ringing or shortly after the wake time.
 */
class SunriseActivity : ComponentActivity() {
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
        // As dim as it gets before the first frame; Compose raises it from there.
        window.attributes = window.attributes.apply { screenBrightness = brightnessAt(0f) }
        val wake = intent.getLongExtra(EXTRA_WAKE, 0L)
        val start = intent.getLongExtra(EXTRA_START, System.currentTimeMillis())
        if (System.currentTimeMillis() >= wake + SunriseNotifications.AFTER_WAKE_MILLIS) {
            finish()
            return
        }
        setContent {
            UhrTheme {
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        now = System.currentTimeMillis()
                        if (now >= wake + SunriseNotifications.AFTER_WAKE_MILLIS) finish()
                        delay(1000)
                    }
                }
                val ringing by RingService.ringing.collectAsStateWithLifecycle()
                LaunchedEffect(ringing) { if (ringing != null) finish() }
                // Progress from the clock, so a late start or a pause catches up.
                val p = sunriseProgress(start, wake, now)
                SideEffect {
                    window.attributes = window.attributes.apply { screenBrightness = brightnessAt(p) }
                }
                SunriseScreen(p, formatClockMillis(this, wake), onStop = { finish() })
            }
        }
    }

    override fun onDestroy() {
        // Only when really closing: a rotation recreates the activity while the sunrise goes on.
        if (isFinishing) SunriseNotifications.cancel(this)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_START = "sunrise_start"
        private const val EXTRA_WAKE = "sunrise_wake"

        fun intent(context: Context, startMillis: Long, wakeMillis: Long) =
            Intent(context, SunriseActivity::class.java)
                .putExtra(EXTRA_START, startMillis)
                .putExtra(EXTRA_WAKE, wakeMillis)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}

/** Window brightness: stays dim for long, as perceived brightness is not linear. */
private fun brightnessAt(p: Float): Float = (0.01f + 0.99f * p * p).coerceIn(0.01f, 1f)

/** Night, deep red, orange, warm pale yellow. */
private val STOPS = listOf(
    0f to Color(0xFF050203),
    0.35f to Color(0xFF4A0D0A),
    0.65f to Color(0xFFC2410C),
    0.85f to Color(0xFFF59E0B),
    1f to Color(0xFFFFF1C9),
)

private fun colorAt(p: Float): Color {
    val x = p.coerceIn(0f, 1f)
    for (i in 1 until STOPS.size) {
        val (p1, c1) = STOPS[i]
        if (x <= p1) {
            val (p0, c0) = STOPS[i - 1]
            return lerp(c0, c1, (x - p0) / (p1 - p0))
        }
    }
    return STOPS.last().second
}

@androidx.compose.runtime.Composable
private fun SunriseScreen(progress: Float, wakeText: String, onStop: () -> Unit) {
    var showStop by remember { mutableStateOf(false) }
    // The light rises from below: the bottom runs ahead of the top.
    val brush = Brush.verticalGradient(listOf(colorAt(progress * 0.6f), colorAt(progress)))
    val onColor = if (progress > 0.75f) Color(0xCC2B1205) else Color(0x99FFFFFF)
    Box(
        Modifier.fillMaxSize().background(brush)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showStop = !showStop },
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(wakeText, style = digitsStyle(56), color = onColor)
            Spacer(Modifier.height(32.dp))
            AnimatedVisibility(showStop, enter = fadeIn(), exit = fadeOut()) {
                OutlinedButton(onClick = onStop) { Text(stringResource(R.string.sunrise_stop), color = onColor) }
            }
        }
    }
}
