package de.privat.uhr.alarm.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.bedtime.ui.wakeDayText
import de.privat.uhr.common.formatDayDate
import de.privat.uhr.core.bedtime.BedtimeCardInfo
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatClockMillis
import de.privat.uhr.ui.theme.digitsStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun AlarmCard(
    alarm: AlarmEntity,
    nextTrigger: Long?,
    /** The day this alarm rings again, if days off drop its next regular ring. */
    againFrom: LocalDate?,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (alarm.enabled) colors.primaryContainer else colors.surfaceContainer, label = "card")
    val content = if (alarm.enabled) colors.onPrimaryContainer else colors.onSurfaceVariant
    val now = ZonedDateTime.now()
    val next = nextTrigger?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }
    val subtitle = when {
        alarm.enabled && alarm.snoozedUntil != null && alarm.snoozedUntil > System.currentTimeMillis() ->
            stringResource(R.string.snoozed_until, formatClockMillis(context, alarm.snoozedUntil))
        // Without a next time there is no day to name (a one-off alarm would wrongly read "Today").
        else -> listOfNotNull(
            alarm.label.ifBlank { null },
            // The date itself, also once it is over and nothing is planned any more.
            alarm.date?.let { dateSummary(context, it, now.toLocalDate()) } ?: next?.let { daysSummary(context, alarm.weekdays, it, now) },
        ).joinToString(", ")
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (alarm.enabled) 36.dp else 24.dp),
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatClock(context, alarm.hour, alarm.minute),
                    style = digitsStyle(52, if (alarm.enabled) FontWeight.Medium else FontWeight.Light),
                )
                Text(subtitle, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (alarm.enabled && againFrom != null) AgainFromText(againFrom)
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
        }
    }
}

/** On a line of its own and never cut off: the reason why the alarm stays silent. */
@Composable
private fun AgainFromText(date: LocalDate) =
    Text(stringResource(R.string.again_from, formatDayDate(date)), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)

/**
 * The bedtime wake-up alarm in the alarm tab: moon and "Bedtime" above the next wake time. Tapping opens the bedtime
 * tab; it is never swiped away. [info] is null while the bedtime settings load.
 */
@Composable
fun BedtimeAlarmCard(
    alarm: AlarmEntity,
    info: BedtimeCardInfo?,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (alarm.enabled) colors.primaryContainer else colors.surfaceContainer, label = "card")
    val content = if (alarm.enabled) colors.onPrimaryContainer else colors.onSurfaceVariant
    val now = ZonedDateTime.now()
    val wake = info?.wake
    val subtitle = when {
        alarm.enabled && alarm.snoozedUntil != null && alarm.snoozedUntil > System.currentTimeMillis() ->
            stringResource(R.string.snoozed_until, formatClockMillis(context, alarm.snoozedUntil))
        info == null -> null
        // Days off right after a pause: the end of the pause is not the next ring.
        alarm.enabled && info.againFrom != null -> null
        info.pausedUntil != null -> stringResource(R.string.bedtime_paused_until, formatDayDate(info.pausedUntil))
        wake != null -> wakeDayText(context, wake, now)
        else -> stringResource(R.string.bedtime_no_wake)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (alarm.enabled) 36.dp else 24.dp),
        color = container,
        contentColor = content,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Bedtime, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.tab_bedtime), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // While loading, the row's own hour and minute (the last applied wake time).
                val hour = wake?.hour ?: alarm.hour.takeIf { info == null }
                val minute = wake?.minute ?: alarm.minute
                if (hour != null) {
                    Text(
                        formatClock(context, hour, minute),
                        style = digitsStyle(52, if (alarm.enabled) FontWeight.Medium else FontWeight.Light),
                    )
                }
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (alarm.enabled) info?.againFrom?.let { AgainFromText(it) }
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
        }
    }
}
