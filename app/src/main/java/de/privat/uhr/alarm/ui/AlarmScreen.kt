package de.privat.uhr.alarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material3.Icon
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.privat.uhr.R
import de.privat.uhr.alarm.data.AlarmEntity
import de.privat.uhr.alarm.data.DaysOffEntity
import de.privat.uhr.common.formatDurationShort
import de.privat.uhr.core.alarm.DaysOff
import de.privat.uhr.core.alarm.againFrom
import de.privat.uhr.core.bedtime.cardInfo
import de.privat.uhr.ui.ScreenHeader
import de.privat.uhr.ui.SwipeToDelete
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun AlarmScreen(
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBedtime: () -> Unit = {},
    vm: AlarmViewModel = viewModel(),
) {
    val context = LocalContext.current
    val res = LocalResources.current
    val alarms by vm.alarms.collectAsStateWithLifecycle()
    val bedtime by vm.bedtime.collectAsStateWithLifecycle()
    val daysOffEntries by vm.daysOff.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<AlarmEntity?>(null) }
    /** The entry in the calendar; id 0 is a new one. */
    var pickingDaysOff by remember { mutableStateOf<DaysOffEntity?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun saved(at: Long) {
        val text = res.getString(R.string.rings_in, formatDurationShort(context, Duration.ofMillis(at - System.currentTimeMillis())))
        scope.launch { snackbar.showSnackbar(text) }
    }

    fun deleteWithUndo(a: AlarmEntity) {
        vm.delete(a)
        scope.launch {
            val r = snackbar.showSnackbar(
                res.getString(R.string.alarm_deleted), actionLabel = res.getString(R.string.undo),
                duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) vm.restore(a)
        }
    }

    fun removeDaysOffWithUndo(e: DaysOffEntity) {
        vm.removeDaysOff(e)
        scope.launch {
            val r = snackbar.showSnackbar(
                res.getString(R.string.days_off_removed), actionLabel = res.getString(R.string.undo),
                duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) vm.saveDaysOff(e)
        }
    }

    val zNow = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault())
    val today = zNow.toLocalDate()
    val addDaysOff = { pickingDaysOff = DaysOffEntity(firstEpochDay = 0, lastEpochDay = 0) }
    // An entry disappears once its last day is over.
    val currentDaysOff = daysOffEntries.orEmpty().filter { it.span.last >= today }
    val off = remember(currentDaysOff) { DaysOff(currentDaysOff.map { it.span }) }

    Box(modifier.fillMaxSize()) {
        val list = alarms.takeIf { daysOffEntries != null }
        val nextAt = list?.filter { it.enabled }?.mapNotNull { vm.nextTriggerMillis(it, off) }?.minOrNull()
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Column(Modifier.padding(bottom = 12.dp)) {
                    ScreenHeader(stringResource(R.string.tab_alarm), onInfo)
                    if (nextAt != null) {
                        Text(
                            stringResource(R.string.next_alarm_in, formatDurationShort(context, Duration.ofMillis(nextAt - now))),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            item { PermissionBanners() }
            if (list != null && list.isEmpty()) {
                item { EmptyAlarms() }
            }
            if (list != null && currentDaysOff.isNotEmpty()) {
                item(key = "days_off") {
                    DaysOffCard(
                        currentDaysOff, today,
                        onAdd = addDaysOff,
                        onEdit = { pickingDaysOff = it },
                        onRemove = ::removeDaysOffWithUndo,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            // The bedtime wake-up alarm comes first and is not swipeable: it is switched off or changed in its own tab.
            list?.firstOrNull { it.kind == AlarmEntity.KIND_BEDTIME }?.let { b ->
                item(key = b.id) {
                    BedtimeAlarmCard(
                        alarm = b,
                        info = bedtime?.cardInfo(zNow),
                        onClick = onOpenBedtime,
                        onToggle = { on -> vm.setEnabled(b.id, on) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            items(list.orEmpty().filter { it.kind != AlarmEntity.KIND_BEDTIME }, key = { it.id }) { a ->
                SwipeToDelete(onDelete = { deleteWithUndo(a) }, stringResource(R.string.delete_alarm), Modifier.animateItem()) {
                    AlarmCard(
                        alarm = a,
                        nextTrigger = vm.nextTriggerMillis(a, off),
                        againFrom = if (a.weekdays.isEmpty || a.ringOnDaysOff) null else againFrom(a.hour, a.minute, a.weekdays, zNow, off),
                        onClick = { editing = a },
                        onToggle = { on -> vm.setEnabled(a.id, on) },
                    )
                }
            }
            // Only repeating alarms skip days off, so without one there is nothing to offer.
            if (currentDaysOff.isEmpty() && list.orEmpty().any { it.kind == AlarmEntity.KIND_BEDTIME || !it.weekdays.isEmpty }) {
                item(key = "add_days_off") {
                    TextButton(onClick = addDaysOff, modifier = Modifier.animateItem()) {
                        Icon(Icons.Outlined.BeachAccess, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.add_days_off))
                    }
                }
            }
        }

        FloatingActionButton(
            containerColor = MaterialTheme.colorScheme.primary,
            onClick = {
                val t = LocalTime.now().plusHours(1).withMinute(0)
                editing = AlarmEntity(hour = t.hour, minute = 0)
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_alarm))
        }
        // Über dem FAB (56 dp + 20 dp Rand), damit die Snackbar ihn nicht verdeckt.
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp))
    }

    pickingDaysOff?.let { e ->
        DaysOffDialog(
            initial = e.span.takeIf { e.id != 0L },
            today = today,
            onDismiss = { pickingDaysOff = null },
            onPick = { s ->
                pickingDaysOff = null
                vm.saveDaysOff(e.copy(firstEpochDay = s.first.toEpochDay(), lastEpochDay = s.last.toEpochDay()))
            },
        )
    }

    editing?.let { a ->
        AlarmEditSheet(
            initial = a,
            isNew = a.id == 0L,
            daysOff = off,
            onDismiss = { editing = null },
            onSave = { draft ->
                editing = null
                if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                vm.save(draft, ::saved)
            },
            onDelete = {
                editing = null
                deleteWithUndo(a)
            },
        )
    }
}

@Composable
private fun EmptyAlarms() {
    Column(
        Modifier.padding(top = 96.dp).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.AlarmOff, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.no_alarms), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.no_alarms_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
    }
}
