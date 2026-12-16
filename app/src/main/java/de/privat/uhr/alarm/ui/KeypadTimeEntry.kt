package de.privat.uhr.alarm.ui

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import de.privat.uhr.core.format.withLocalDigits
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.privat.uhr.R

/** Nummernblock für die Uhrzeit-Eingabe direkt im Bearbeiten-Sheet (statt eines eigenen Popups). */
@Composable
fun TimeNumberPad(onDigit: (Int) -> Unit, onBackspace: () -> Unit, modifier: Modifier = Modifier) {
    val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9), listOf(-1, 0, -2))
    // Number pads keep 1 2 3 from left to right in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { k ->
                    when (k) {
                        -1 -> Spacer(Modifier.size(KeySize))
                        -2 -> FilledTonalIconButton(onClick = onBackspace, modifier = Modifier.size(KeySize)) {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = stringResource(R.string.delete_digit))
                        }
                        else -> FilledTonalIconButton(onClick = { onDigit(k) }, modifier = Modifier.size(KeySize)) {
                            Text("$k".withLocalDigits(), style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                }
            }
        }
    }
    }
}

private val KeySize = 64.dp
