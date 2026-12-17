package de.privat.uhr.alarm.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Column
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
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatClockMillis
import de.privat.uhr.ui.theme.digitsStyle
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun AlarmCard(
    alarm: AlarmEntity,
    nextTrigger: Long?,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (alarm.enabled) colors.primaryContainer else colors.surfaceContainer, label = "card")
    val content = if (alarm.enabled) colors.onPrimaryContainer else colors.onSurfaceVariant
    val now = ZonedDateTime.now()
    val next = nextTrigger?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) } ?: now
    val subtitle = when {
        alarm.enabled && alarm.snoozedUntil != null && alarm.snoozedUntil > System.currentTimeMillis() ->
            stringResource(R.string.snoozed_until, formatClockMillis(context, alarm.snoozedUntil))
        else -> listOfNotNull(alarm.label.ifBlank { null }, daysSummary(context, alarm.weekdays, next, now)).joinToString(", ")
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
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
        }
    }
}
