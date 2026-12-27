package de.privat.uhr.worldclock.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.privat.uhr.R
import de.privat.uhr.common.formatClock
import de.privat.uhr.common.formatClockWithSeconds
import de.privat.uhr.core.format.withLocalDigits
import de.privat.uhr.core.worldclock.dayShift
import de.privat.uhr.core.worldclock.matchesSearch
import de.privat.uhr.core.worldclock.offsetMinutes
import de.privat.uhr.core.worldclock.searchRank
import de.privat.uhr.ui.ScreenHeader
import de.privat.uhr.ui.SwipeToDelete
import de.privat.uhr.ui.theme.digitsStyle
import de.privat.uhr.worldclock.Cities
import de.privat.uhr.worldclock.City
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun WorldClockScreen(onInfo: () -> Unit, modifier: Modifier = Modifier, vm: WorldClockViewModel = viewModel()) {
    val res = LocalResources.current
    val zones by vm.zones.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var picking by rememberSaveable { mutableStateOf(false) }
    val now = rememberClock(60_000)
    // Read on every tick, so a new time zone (travel, settings) shows up within a minute.
    val home = remember(now) { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]

    fun removeWithUndo(zoneId: String, index: Int) {
        vm.remove(zoneId)
        scope.launch {
            val r = snackbar.showSnackbar(
                res.getString(R.string.city_removed), actionLabel = res.getString(R.string.undo),
                duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) vm.restore(zoneId, index)
        }
    }

    Box(modifier.fillMaxSize()) {
        val list = zones
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Column(Modifier.padding(bottom = 12.dp)) {
                    ScreenHeader(stringResource(R.string.tab_world_clock), onInfo)
                    LocalNow(home, locale)
                }
            }
            if (list != null && list.isEmpty()) item { EmptyCities() }
            items(list.orEmpty(), key = { it }) { zoneId ->
                SwipeToDelete(
                    onDelete = { removeWithUndo(zoneId, list.orEmpty().indexOf(zoneId)) },
                    deleteLabel = stringResource(R.string.remove_city),
                    modifier = Modifier.animateItem(),
                    corner = 24.dp,
                ) {
                    CityCard(remember(zoneId, locale) { Cities.of(zoneId, locale) }, now, home)
                }
            }
        }

        FloatingActionButton(
            containerColor = MaterialTheme.colorScheme.primary,
            onClick = { picking = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_city))
        }
        // Above the FAB (56 dp + 20 dp margin), so the snackbar does not cover it.
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp))
    }

    if (picking) {
        LaunchedEffect(Unit) { vm.loadCities() }
        val cities by vm.cities.collectAsStateWithLifecycle()
        CityPicker(
            cities = cities,
            taken = zones.orEmpty().toSet(),
            now = now,
            onPick = { vm.add(it); picking = false },
            onDismiss = { picking = false },
        )
    }
}

/** Current time in milliseconds, renewed at the start of every [periodMs] while the screen is visible. */
@Composable
private fun rememberClock(periodMs: Long): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(periodMs - now % periodMs + 20)
            }
        }
    }
    return now
}

/** The time here with seconds, large, with the date and the city of the phone's time zone below. */
@Composable
private fun LocalNow(home: ZoneId, locale: Locale) {
    val context = LocalContext.current
    // Ticks in here, so the city cards are not redrawn every second.
    val now = rememberClock(1_000)
    val t = Instant.ofEpochMilli(now).atZone(home)
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM") }
    val date = t.format(DateTimeFormatter.ofPattern(pattern, locale)).withLocalDigits(locale)
    val city = remember(home, locale) { Cities.of(home.id, locale).name }
    Column(Modifier.padding(start = 8.dp, top = 8.dp)) {
        val time = formatClockWithSeconds(context, t.toLocalTime())
        val spoken = formatClock(context, t.hour, t.minute)
        val style = digitsStyle(64, FontWeight.Medium)
        Text(
            buildAnnotatedString {
                append(time.upToMinutes)
                withStyle(SpanStyle(fontSize = 0.65.em, color = MaterialTheme.colorScheme.primary)) { append(time.seconds) }
                append(time.rest)
            },
            style = style,
            maxLines = 1,
            // Smaller instead of cut off with AM/PM on a narrow screen or with a large system font.
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
            // Without the seconds, so a screen reader does not get a new text every second.
            modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        )
        Text(
            "$date · $city", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CityCard(city: City, now: Long, home: ZoneId) {
    val context = LocalContext.current
    val at = Instant.ofEpochMilli(now)
    val zone = ZoneId.of(city.zoneId)
    val t = at.atZone(zone)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(city.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    difference(context, dayShift(at, home, zone), offsetMinutes(at, home, zone)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Text(formatClock(context, t.hour, t.minute), style = digitsStyle(40, FontWeight.Medium))
        }
    }
}

/** „Morgen, 8 Std. voraus“: day compared to here, then how far the clock is ahead or behind. */
private fun difference(context: Context, day: Int, minutes: Int): String {
    val dayText = when {
        day > 0 -> context.getString(R.string.tomorrow)
        day < 0 -> context.getString(R.string.yesterday)
        else -> context.getString(R.string.today)
    }
    val offset = when {
        minutes > 0 -> context.getString(R.string.time_ahead, hoursAndMinutes(context, minutes))
        minutes < 0 -> context.getString(R.string.time_behind, hoursAndMinutes(context, abs(minutes)))
        else -> context.getString(R.string.same_time)
    }
    return "$dayText, $offset"
}

private fun hoursAndMinutes(context: Context, minutes: Int): String = buildList {
    if (minutes >= 60) add(context.getString(R.string.dur_hours, minutes / 60))
    if (minutes % 60 != 0) add(context.getString(R.string.dur_minutes, minutes % 60))
}.joinToString(" ")

@Composable
private fun EmptyCities() {
    Column(Modifier.padding(top = 72.dp).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.no_cities), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.no_cities_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CityPicker(cities: List<City>?, taken: Set<String>, now: Long, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxHeight()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_city)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear_search)) }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
            Spacer(Modifier.height(8.dp))
            val shown = remember(cities, query, taken) {
                cities?.filter { it.zoneId !in taken && matchesSearch(query, it.searchText) }
                    ?.sortedBy { searchRank(query, it.name) } // stable: alphabetical within each rank
            }
            when {
                shown == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                shown.isEmpty() -> Text(
                    stringResource(R.string.no_city_found), style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                )
                else -> LazyColumn(Modifier.fillMaxWidth()) {
                    items(shown, key = { it.zoneId }) { city ->
                        val t = Instant.ofEpochMilli(now).atZone(ZoneId.of(city.zoneId))
                        ListItem(
                            headlineContent = { Text(city.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = if (city.country.isEmpty()) null else {
                                { Text(city.country, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            },
                            trailingContent = { Text(formatClock(context, t.hour, t.minute), style = MaterialTheme.typography.bodyLarge) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.padding(horizontal = 8.dp).clickableRow { onPick(city.zoneId) },
                        )
                    }
                    item { Spacer(Modifier.width(1.dp).height(24.dp)) }
                }
            }
        }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.then(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick))
