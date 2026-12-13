package de.privat.uhr.common

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Eigene Auswahl der Wecktöne; [onPicked] bekommt die gewählte URI (null = Standard).
 * Rückgabe: Funktion zum Öffnen mit der aktuell gewählten URI.
 *
 * Bewusst keine System-Tonauswahl: Hersteller ersetzen sie (Xiaomi: „Themen“ öffnet nur den Theme-Store,
 * Nothing: Glyph-Auswahl gibt keinen Ton zurück), sodass die Auswahl dort nie ankommt.
 */
@Composable
fun rememberRingtonePicker(onPicked: (String?) -> Unit): (current: String?) -> Unit {
    var open by remember { mutableStateOf<Opened?>(null) }
    open?.let { o ->
        RingtoneDialog(
            initial = o.current,
            onDismiss = { open = null },
            onConfirm = { open = null; onPicked(it) },
        )
    }
    return { current -> open = Opened(current) }
}

/** Eigene Klasse statt String?, damit zweimal Öffnen mit null den Dialog trotzdem neu startet. */
private class Opened(val current: String?)

private class Tone(val uri: String?, val title: String)

@Composable
private fun RingtoneDialog(initial: String?, onDismiss: () -> Unit, onConfirm: (String?) -> Unit) {
    val context = LocalContext.current
    var tones by remember { mutableStateOf<List<Tone>?>(null) }
    var selected by remember { mutableStateOf(initial) }
    val preview = remember { Preview(context) }
    DisposableEffect(Unit) { onDispose { preview.stop() } }
    LaunchedEffect(Unit) { tones = withContext(Dispatchers.IO) { loadAlarmTones(context) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sound)) },
        text = {
            val list = tones
            if (list == null) {
                CircularProgressIndicator(Modifier.padding(24.dp))
            } else {
                val state = rememberLazyListState()
                // Gewählten Ton beim Öffnen sichtbar machen (eine Zeile Luft darüber).
                LaunchedEffect(list) {
                    val i = list.indexOfFirst { sameTone(it.uri, selected) }
                    if (i > 0) state.scrollToItem(i - 1)
                }
                LazyColumn(Modifier.heightIn(max = 420.dp), state = state) {
                    items(list, key = { it.uri ?: "" }) { t ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable(role = Role.RadioButton) { selected = t.uri; preview.play(t.uri) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = sameTone(t.uri, selected), onClick = null, modifier = Modifier.padding(end = 12.dp))
                            Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Gleicher Ton trotz anderer Schreibweise: Die System-Auswahl liefert z. B.
 * „content://0@media/internal/audio/media/10?title=reflect&canonical=1“, die Liste „content://media/internal/audio/media/10“.
 */
private fun sameTone(a: String?, b: String?): Boolean = normalize(a) == normalize(b)

private fun normalize(uri: String?): String? {
    val u = uri?.let(Uri::parse) ?: return null
    if (u == RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)) return null
    val authority = u.authority?.substringAfter('@')
    return "${u.scheme}://$authority${u.path}"
}

/** „Standard“ zuerst, danach alle Wecktöne des Systems, ohne doppelte Namen. */
private fun loadAlarmTones(context: Context): List<Tone> {
    val result = mutableListOf(Tone(null, ringtoneTitle(context, null)))
    runCatching {
        val rm = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
        val c = rm.cursor
        val seen = mutableSetOf<String>()
        while (c.moveToNext()) {
            val title = cleanTitle(c.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue)
            val uri = rm.getRingtoneUri(c.position) ?: continue
            if (seen.add(title)) result += Tone(uri.toString(), title)
        }
        c.close()
    }
    return result
}

/** Spielt den angetippten Ton einmal kurz an (Alarm-Lautstärke), wie in der System-Auswahl. */
private class Preview(private val context: Context) {
    private var current: Ringtone? = null

    fun play(uri: String?) {
        stop()
        val u = uri?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        current = runCatching {
            RingtoneManager.getRingtone(context, u)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = false
                play()
            }
        }.getOrNull()
    }

    fun stop() {
        current?.runCatching { stop() }
        current = null
    }
}

/**
 * Manche Töne tragen statt eines Namens eine Ressourcen-Adresse als Titel
 * (z. B. „android.resource://com.google.android.soundpicker/string/awaken“) → „Awaken“.
 */
private fun cleanTitle(title: String): String =
    if (title.startsWith("android.resource://")) {
        title.substringAfterLast('/').replace('_', ' ').replaceFirstChar { it.uppercase() }
    } else title

/** Anzeigename eines Wecktons; null oder System-Standard → „Standard (Name)“. */
fun ringtoneTitle(context: Context, uri: String?): String {
    val def = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    val u = uri?.let(Uri::parse)
    return runCatching {
        if (u == null || u == def) {
            val actual = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            val name = actual?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) }?.let(::cleanTitle)
            if (name != null) context.getString(R.string.default_sound_named, name) else context.getString(R.string.default_sound)
        } else {
            RingtoneManager.getRingtone(context, u)?.getTitle(context)?.let(::cleanTitle) ?: context.getString(R.string.default_sound)
        }
    }.getOrDefault(context.getString(R.string.default_sound))
}
