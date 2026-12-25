package de.privat.uhr.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.common.AppIcon
import de.privat.uhr.common.AppIcons

/** App icon choice: one tile per icon, the chosen one framed. Switching changes the launcher entry (AppIcons).
 *  Sits on the shared info page as its extra. */
@Composable
fun AppIconPicker() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(AppIcons.current(context)) }
    var failed by remember { mutableStateOf(false) }
    fun select(next: AppIcon) {
        val before = selected
        failed = !AppIcons.set(context, next)
        selected = AppIcons.current(context)
        if (selected != before) runCatching { context.startActivity(AppIcons.reopenIntent(context, selected)) }
    }
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.app_icon), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 12.dp),
        )
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcon.entries.forEach { option ->
                val chosen = option == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { select(option) })
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.border(
                            BorderStroke(if (chosen) 3.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            RoundedCornerShape(19.dp),
                        ).padding(5.dp),
                    ) { AppIconTile(option, 56.dp) }
                    Text(
                        stringResource(option.label), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                        color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            stringResource(if (failed) R.string.app_icon_failed else R.string.app_icon_hint),
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** An app icon as the launcher draws it: painterResource cannot load adaptive icons, so the foreground sits on its
 *  background (white or black). 72 of the 108 dp of the layer are visible. */
@Composable
private fun AppIconTile(icon: AppIcon, size: Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(if (icon.dark) Color.Black else Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon.foreground), contentDescription = null, modifier = Modifier.requiredSize(size * 1.5f))
    }
}
