package de.privat.uhr.alarm.ring

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import de.privat.uhr.core.format.withLocalDigits
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.common.formatClockMillis
import de.privat.uhr.common.is24h
import de.privat.uhr.ui.theme.digitsStyle
import kotlinx.coroutines.delay

@Composable
fun RingScreen(
    info: RingInfo,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
    onPlusMinute: () -> Unit,
) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.92f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )
    val colors = MaterialTheme.colorScheme

    Column(
        Modifier.fillMaxSize().background(colors.surfaceContainerLowest).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(132.dp).scale(scale).background(colors.primaryContainer, CircleShape))
            Icon(
                if (info.kind == RingInfo.Kind.ALARM) Icons.Rounded.Alarm else Icons.Rounded.HourglassBottom,
                contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(56.dp),
            )
        }
        Spacer(Modifier.height(40.dp))
        // With AM/PM the time is too wide for one line at full size.
        Text(
            formatClockMillis(context, now), style = digitsStyle(if (is24h(context)) 88 else 64, FontWeight.Medium),
            color = colors.onSurface, textAlign = TextAlign.Center,
        )
        Text(
            info.title, style = MaterialTheme.typography.headlineSmall, color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
        )
        if (info.kind == RingInfo.Kind.TIMER && info.title != info.timeText) {
            Text(info.timeText, style = MaterialTheme.typography.titleMedium, color = colors.error, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.weight(1.2f))
        val big = Modifier.fillMaxWidth().height(88.dp)
        when (info.kind) {
            RingInfo.Kind.ALARM -> {
                // Beenden bewusst per Wischen (kein versehentliches Ausschalten im Halbschlaf),
                // Schlummern als großer, leicht erreichbarer Knopf ganz unten.
                SwipeToDismissSlider(stringResource(R.string.swipe_to_dismiss), onDismiss)
                if (info.snoozeMinutes > 0) {
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onSnooze, modifier = Modifier.fillMaxWidth().height(128.dp)) {
                        Text(
                            pluralStringResource(R.plurals.snooze_for, info.snoozeMinutes, info.snoozeMinutes),
                            style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            RingInfo.Kind.TIMER -> {
                FilledTonalButton(onClick = onPlusMinute, modifier = big) {
                    Text(stringResource(R.string.plus_one_minute).withLocalDigits(), style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDismiss, modifier = big) {
                    Text(stringResource(R.string.stop), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Drag the handle to the far end (right, or left in right-to-left languages) → [onDismiss]. Letting go earlier springs back. */
@Composable
private fun SwipeToDismissSlider(label: String, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // Einfacher Float statt Animatable: ein später Drag-Schritt darf nichts abbrechen.
    var offset by remember { mutableFloatStateOf(0f) }
    var trackWidth by remember { mutableIntStateOf(0) }
    val thumb = 64.dp
    val pad = 6.dp
    val maxOffset = with(density) { (trackWidth - (thumb + pad * 2).toPx()).coerceAtLeast(0f) }
    var done by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxWidth().height(thumb + pad * 2)
            .background(colors.surfaceContainerHigh, CircleShape)
            .onSizeChanged { trackWidth = it.width }
            .semantics { onClick(label) { onDismiss(); true } },
        contentAlignment = Alignment.CenterStart,
    ) {
        val progress = if (maxOffset > 0f) offset / maxOffset else 0f
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurfaceVariant.copy(alpha = 1f - progress),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = thumb + pad),
        )
        Box(
            Modifier.padding(pad)
                .offset { IntOffset(offset.roundToInt(), 0) }
                .size(thumb)
                .background(colors.primary, CircleShape)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !done,
                    reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
                    state = rememberDraggableState { d -> offset = (offset + d).coerceIn(0f, maxOffset) },
                    onDragStopped = {
                        if (offset >= maxOffset * 0.85f) {
                            // Erst beenden, dann animieren – die Animation darf das Beenden nie verhindern.
                            done = true
                            onDismiss()
                            animate(offset, maxOffset) { v, _ -> offset = v }
                        } else {
                            animate(offset, 0f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { v, _ -> offset = v }
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = colors.onPrimary)
        }
    }
}
