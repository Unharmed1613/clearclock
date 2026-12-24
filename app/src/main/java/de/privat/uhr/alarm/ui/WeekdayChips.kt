package de.privat.uhr.alarm.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.common.formatDayDate
import de.privat.uhr.core.alarm.Weekdays
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Wochentage in der Reihenfolge der Region (z. B. Montag zuerst in DE, Sonntag in US). */
fun orderedDays(locale: Locale = Locale.getDefault()): List<DayOfWeek> {
    val first = WeekFields.of(locale).firstDayOfWeek
    return (0L..6L).map { first.plus(it) }
}

@Composable
fun WeekdayChips(days: Weekdays, onToggle: (DayOfWeek) -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        orderedDays(locale).forEach { day ->
            val on = day in days
            Surface(
                onClick = { onToggle(day) },
                shape = if (on) RoundedCornerShape(14.dp) else CircleShape,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(42.dp).semantics {
                    role = Role.Checkbox
                    selected = on
                    contentDescription = day.getDisplayName(TextStyle.FULL, locale)
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        day.getDisplayName(TextStyle.NARROW, locale),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/** "Today", "Tomorrow" or the date, e.g. "Sun, Dec 20". */
fun dateSummary(context: Context, date: LocalDate, today: LocalDate): String = when (date) {
    today -> context.getString(R.string.today)
    today.plusDays(1) -> context.getString(R.string.tomorrow)
    else -> formatDayDate(date, today)
}

/** „Täglich“, „Werktags“, „Wochenende“, „Mo, Mi“ – oder bei einmaligen Weckern „Heute“/„Morgen“/Datum. */
fun daysSummary(context: Context, days: Weekdays, next: ZonedDateTime, now: ZonedDateTime): String {
    val locale = Locale.getDefault()
    return when {
        days.isEmpty -> dateSummary(context, next.toLocalDate(), now.toLocalDate())
        days.mask == 0b1111111 -> context.getString(R.string.every_day)
        days.mask == 0b0011111 -> context.getString(R.string.weekdays)
        days.mask == 0b1100000 -> context.getString(R.string.weekend)
        else -> orderedDays(locale).filter { it in days }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
}
