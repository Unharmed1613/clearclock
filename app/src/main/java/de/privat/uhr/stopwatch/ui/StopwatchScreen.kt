package de.privat.uhr.stopwatch.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import de.privat.uhr.core.format.formatStopwatch
import de.privat.uhr.core.stopwatch.StopwatchState
import de.privat.uhr.ui.ScreenHeader
import de.privat.uhr.ui.theme.digitsStyle

@Composable
fun StopwatchScreen(onInfo: () -> Unit, modifier: Modifier = Modifier, vm: StopwatchViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val state = s ?: StopwatchState.IDLE
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.isRunning) {
        now = SystemClock.elapsedRealtime()
        while (state.isRunning) withFrameMillis { now = SystemClock.elapsedRealtime() }
    }
    val elapsed = state.elapsed(now)

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader(stringResource(R.string.tab_stopwatch), onInfo, Modifier.padding(bottom = 12.dp))
        Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            BigTime(elapsed, dimmed = !state.isRunning && !state.isIdle)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
            val durations = state.lapDurations()
            val fastest = state.fastestLapIndex()
            val slowest = state.slowestLapIndex()
            items(durations.indices.reversed().toList(), key = { it }) { i ->
                LapRow(i + 1, durations[i], state.laps[i], when (i) {
                    fastest -> MaterialTheme.colorScheme.primary
                    slowest -> MaterialTheme.colorScheme.error
                    else -> null
                })
            }
        }
        Controls(state, vm)
        Spacer(Modifier.height(16.dp))
    }
}

/** Minuten:Sekunden groß, Hundertstel kleiner in Akzentfarbe. */
@Composable
private fun BigTime(ms: Long, dimmed: Boolean) {
    val text = formatStopwatch(ms)
    val main = text.substringBeforeLast('.')
    val hundredths = text.substringAfterLast('.')
    val colors = MaterialTheme.colorScheme
    Text(
        buildAnnotatedString {
            append(main)
            withStyle(SpanStyle(fontSize = 44.sp, color = colors.primary)) { append(".$hundredths") }
        },
        style = digitsStyle(if (main.length > 5) 64 else 84, FontWeight.Medium),
        color = if (dimmed) colors.onSurfaceVariant else colors.onSurface,
    )
}

@Composable
private fun LapRow(number: Int, lap: Long, total: Long, marker: Color?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(marker ?: Color.Transparent, CircleShape))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.lap_n, number), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            formatStopwatch(lap), style = digitsStyle(18, FontWeight.Medium),
            color = marker ?: MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(end = 24.dp),
        )
        Text(formatStopwatch(total), style = digitsStyle(18), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Controls(state: StopwatchState, vm: StopwatchViewModel) {
    // Gleiche Höhe wie der Start-Button beim Timer.
    val big = Modifier.height(64.dp)
    val title = MaterialTheme.typography.titleLarge
    // Gleicher Ton wie die Plus-Buttons bei Wecker und Timer.
    val startColors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
    when {
        state.isIdle -> Button(onClick = vm::start, modifier = big.fillMaxWidth(), colors = startColors) { Text(stringResource(R.string.start), style = title) }
        state.isRunning -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = vm::pause, modifier = big.weight(1.3f),
                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer),
            ) { Text(stringResource(R.string.stop_watch), style = title) }
            FilledTonalButton(onClick = vm::lap, modifier = big.weight(1f)) { Text(stringResource(R.string.lap), style = title) }
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Gleich breit + schmaleres Padding: „Zurücksetzen" passt sonst nicht in eine Zeile.
            val pad = PaddingValues(horizontal = 12.dp)
            Button(onClick = vm::start, modifier = big.weight(1f), contentPadding = pad, colors = startColors) {
                Text(stringResource(R.string.resume), style = title, maxLines = 1, softWrap = false)
            }
            FilledTonalButton(onClick = vm::reset, modifier = big.weight(1f), contentPadding = pad) {
                Text(stringResource(R.string.reset), style = title, maxLines = 1, softWrap = false)
            }
        }
    }
}
