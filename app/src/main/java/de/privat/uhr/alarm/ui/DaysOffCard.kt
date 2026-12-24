package de.privat.uhr.alarm.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.alarm.data.DaysOffEntity
import de.privat.uhr.common.formatSpan
import de.privat.uhr.core.alarm.DateSpan
import java.time.LocalDate

/** Dates this many years ahead can be picked. */
private const val YEARS_AHEAD = 5

/** The days off, above the alarms they silence. */
@Composable
fun DaysOffCard(
    entries: List<DaysOffEntity>,
    today: LocalDate,
    onAdd: () -> Unit,
    onEdit: (DaysOffEntity) -> Unit,
    onRemove: (DaysOffEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(28.dp), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = 8.dp, bottom = 12.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.BeachAccess, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.days_off), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onAdd) { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_days_off)) }
            }
            entries.forEach { e ->
                Row(
                    Modifier.fillMaxWidth().clickable { onEdit(e) }.padding(start = 24.dp, end = 12.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val text = formatSpan(e.span, today)
                    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onRemove(e) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "${stringResource(R.string.remove_days_off)}, $text", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/** Picks a single day (no end chosen) or a range. [initial] is null for a new entry. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaysOffDialog(initial: DateSpan?, today: LocalDate, onDismiss: () -> Unit, onPick: (DateSpan) -> Unit) {
    // An entry that has already begun may start last year.
    val firstYear = minOf(today.year, initial?.first?.year ?: today.year)
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initial?.first?.toPickerMillis(),
        initialSelectedEndDateMillis = initial?.takeIf { it.last != it.first }?.last?.toPickerMillis(),
        initialDisplayedMonthMillis = maxOf(initial?.first ?: today, today).toPickerMillis(),
        // Also covers dates entered before the clock was set back.
        yearRange = firstYear..maxOf(today.year + YEARS_AHEAD, initial?.last?.year ?: 0),
        selectableDates = remember(today) { FromToday(today) },
    )
    val first = state.selectedStartDateMillis?.let(::fromPickerMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = first != null,
                onClick = { first?.let { onPick(DateSpan(it, state.selectedEndDateMillis?.let(::fromPickerMillis) ?: it)) } },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DateRangePicker(
            state = state,
            title = { PickerTitle(stringResource(R.string.days_off)) },
            headline = {
                Text(
                    first?.let { formatSpan(DateSpan(it, state.selectedEndDateMillis?.let(::fromPickerMillis) ?: it), today) }
                        ?: stringResource(R.string.days_off_pick),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                )
            },
            modifier = Modifier.weight(1f),
        )
    }
}

/** Picks the date of a one-time alarm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmDateDialog(initial: LocalDate, today: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = maxOf(initial, today).toPickerMillis(),
        yearRange = today.year..maxOf(today.year + YEARS_AHEAD, initial.year),
        selectableDates = remember(today) { FromToday(today) },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = { state.selectedDateMillis?.let { onPick(fromPickerMillis(it)) } },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(state = state, title = { PickerTitle(stringResource(R.string.alarm_date)) })
    }
}

@Composable
private fun PickerTitle(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp))

@OptIn(ExperimentalMaterial3Api::class)
private class FromToday(private val today: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = fromPickerMillis(utcTimeMillis) >= today
    override fun isSelectableYear(year: Int) = year >= today.year
}

/** The pickers work with midnight UTC of a date. */
private fun LocalDate.toPickerMillis(): Long = toEpochDay() * 86_400_000L
private fun fromPickerMillis(millis: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(millis, 86_400_000L))
