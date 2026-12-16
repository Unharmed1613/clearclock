package de.privat.uhr.alarm.ui

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import java.text.DateFormatSymbols
import de.privat.uhr.core.format.withLocalDigits
import de.privat.uhr.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.privat.uhr.ui.theme.digitsStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

private val ItemHeight = 72.dp
private const val LOOPS = 1000

/**
 * Uhrzeit-Auswahl mit zwei endlosen Drehrollen (Stunden, Minuten), bei 12 h zusätzlich AM/PM.
 * Tipp auf die markierte Zeile öffnet die Ziffern-Eingabe ([onTapCenter]).
 */
@Composable
fun WheelTimePicker(
    hour: Int,
    minute: Int,
    is24h: Boolean,
    onChange: (hour: Int, minute: Int) -> Unit,
    onTapCenter: () -> Unit,
    modifier: Modifier = Modifier,
    invalid: Boolean = false,
) {
    val current by rememberUpdatedState(hour to minute)
    val colors = MaterialTheme.colorScheme
    val editTime = stringResource(R.string.enter_time)
    val amPm = DateFormatSymbols.getInstance(LocalConfiguration.current.locales[0]).amPmStrings
    // Times read hours : minutes from left to right, in Arabic too.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(modifier.fillMaxWidth().height(ItemHeight * 3), contentAlignment = Alignment.Center) {
        // Auswahl-Band
        Box(
            Modifier.fillMaxWidth().height(ItemHeight)
                .background(if (invalid) colors.errorContainer else colors.primaryContainer, RoundedCornerShape(28.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTapCenter)
                .semantics { contentDescription = editTime },
        )
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (is24h) {
                Wheel(count = 24, value = hour, label = { "%02d".format(it) }, width = 112.dp, onTapCenter = onTapCenter) {
                    onChange(it, current.second)
                }
            } else {
                val h12 = (hour % 12).let { if (it == 0) 12 else it }
                Wheel(count = 12, value = h12 - 1, label = { "${it + 1}".withLocalDigits() }, width = 112.dp, onTapCenter = onTapCenter) { idx ->
                    val pm = current.first >= 12
                    val h = (idx + 1) % 12 + if (pm) 12 else 0
                    onChange(h, current.second)
                }
            }
            Text(":", style = digitsStyle(56, FontWeight.Medium), color = colors.onPrimaryContainer)
            Wheel(count = 60, value = minute, label = { "%02d".format(it) }, width = 112.dp, onTapCenter = onTapCenter) {
                onChange(current.first, it)
            }
            if (!is24h) {
                Wheel(count = 2, value = if (hour >= 12) 1 else 0, label = { amPm[it] }, width = 72.dp, loop = false, small = true, onTapCenter = onTapCenter) { pm ->
                    val h = current.first % 12 + if (pm == 1) 12 else 0
                    onChange(h, current.second)
                }
            }
        }
    }
    }
}

/** Schlummer-Dauer im selben Drehrollen-Stil wie die Weckzeit: 1–[max] Minuten. */
@Composable
fun SnoozeWheelPicker(minutes: Int, max: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().height(ItemHeight * 3), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(ItemHeight).background(colors.primaryContainer, RoundedCornerShape(28.dp)))
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Wheel(count = max, value = (minutes - 1).coerceIn(0, max - 1), label = { "${it + 1}".withLocalDigits() }, width = 112.dp, onTapCenter = {}) {
                onChange(it + 1)
            }
            Text(
                pluralStringResource(R.plurals.minutes_unit, minutes),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun Wheel(
    count: Int,
    value: Int,
    label: (Int) -> String,
    width: Dp,
    loop: Boolean = true,
    small: Boolean = false,
    onTapCenter: () -> Unit,
    onValue: (Int) -> Unit,
) {
    val total = if (loop) count * LOOPS else count
    val start = if (loop) count * (LOOPS / 2) + value else value
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val haptics = LocalHapticFeedback.current
    val itemPx = with(LocalDensity.current) { ItemHeight.toPx() }
    val centered by remember { derivedStateOf { state.centeredIndex(itemPx) } }
    val latestOnValue by rememberUpdatedState(onValue)
    val latestValue by rememberUpdatedState(value)
    // true, solange wir selbst scrollen (Ziffern-Eingabe) – dann keine Werte zurückmelden.
    var programmatic by remember { mutableStateOf(false) }

    // Jeden Wert in der Mitte sofort melden (mit Haptik-Tick). Früher erst beim Stillstand –
    // wer direkt nach dem Schwung OK/Speichern drückte, bekam den alten Wert.
    LaunchedEffect(state) {
        snapshotFlow { centered }.distinctUntilChanged().drop(1).collect {
            if (programmatic) return@collect
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            val v = it % count
            if (v != latestValue) latestOnValue(v)
        }
    }
    // Externe Änderung (z. B. Ziffern-Eingabe) → Rolle auf kürzestem Weg nachführen.
    LaunchedEffect(value) {
        val cur = centered % count
        if (cur == value || state.isScrollInProgress) return@LaunchedEffect
        var diff = (value - cur + count) % count
        if (loop && diff > count / 2) diff -= count
        if (!loop) diff = value - cur
        programmatic = true
        try {
            state.animateScrollToItem((centered + diff).coerceIn(0, total - 1))
        } finally {
            programmatic = false
        }
    }

    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = ItemHeight),
        modifier = Modifier.width(width).height(ItemHeight * 3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(total) { i ->
            val distance = abs(i - centered)
            val selected = distance == 0
            Box(
                Modifier.height(ItemHeight).fillMaxWidth()
                    .then(if (selected) Modifier.clickable(onClick = onTapCenter) else Modifier)
                    .graphicsLayer {
                        alpha = if (selected) 1f else 0.38f
                        val s = if (selected) 1f else 0.78f
                        scaleX = s; scaleY = s
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(i % count),
                    style = if (small) MaterialTheme.typography.titleLarge else digitsStyle(56, if (selected) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private fun LazyListState.centeredIndex(itemPx: Float): Int =
    firstVisibleItemIndex + if (firstVisibleItemScrollOffset > itemPx / 2) 1 else 0
