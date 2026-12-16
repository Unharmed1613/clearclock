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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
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
        val lapLabel = stringResource(R.string.lap_time)
        val totalLabel = stringResource(R.string.lap_total)
        val timeWidth = timeColumnWidth(formatStopwatch(state.laps.lastOrNull() ?: 0L), lapLabel, totalLabel)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
            // Inside the list, so it never takes space from the buttons when the screen is short.
            if (state.laps.isNotEmpty()) stickyHeader(key = "header") { LapHeader(lapLabel, totalLabel, timeWidth) }
            val durations = state.lapDurations()
            val fastest = state.fastestLapIndex()
            val slowest = state.slowestLapIndex()
            items(durations.indices.reversed().toList(), key = { it }) { i ->
                LapRow(i + 1, durations[i], state.laps[i], timeWidth, when (i) {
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

private val lapTimeStyle get() = digitsStyle(18, FontWeight.Medium)
private val lapGap = 24.dp

/** Gleiche Breite für beide Zeitspalten, damit die Kopfzeile genau über den Zeiten steht. */
@Composable
private fun timeColumnWidth(longestTime: String, vararg labels: String): Dp {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val px = maxOf(
        measurer.measure(longestTime, lapTimeStyle).size.width,
        labels.maxOf { measurer.measure(it, labelStyle).size.width },
    )
    return with(LocalDensity.current) { px.toDp() }
}

@Composable
private fun LapHeader(lapLabel: String, totalLabel: String, timeWidth: Dp) {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    // Background so the laps scroll underneath instead of showing through.
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(bottom = 2.dp)) {
        Spacer(Modifier.width(20.dp))
        Text(stringResource(R.string.lap), style = style, color = color, modifier = Modifier.weight(1f))
        HeaderCell(lapLabel, style, color, timeWidth, Modifier.padding(end = lapGap))
        HeaderCell(totalLabel, style, color, timeWidth)
    }
}

@Composable
private fun HeaderCell(text: String, style: TextStyle, color: Color, width: Dp, modifier: Modifier = Modifier) {
    Text(text, style = style, color = color, textAlign = TextAlign.End, maxLines = 1, modifier = modifier.width(width))
}

@Composable
private fun LapRow(number: Int, lap: Long, total: Long, timeWidth: Dp, marker: Color?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(marker ?: Color.Transparent, CircleShape))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.lap_n, number), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            formatStopwatch(lap), style = lapTimeStyle, textAlign = TextAlign.End,
            color = marker ?: MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(end = lapGap).width(timeWidth),
        )
        Text(
            formatStopwatch(total), style = lapTimeStyle.copy(fontWeight = FontWeight.Normal), textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(timeWidth),
        )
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
