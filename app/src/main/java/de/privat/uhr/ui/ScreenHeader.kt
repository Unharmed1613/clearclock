package de.privat.uhr.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.privat.uhr.R

/** Title of a tab. The info button always stays in the top right corner, [actions] go to its left. */
@Composable
fun ScreenHeader(
    title: String,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.padding(start = 8.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
        actions()
        IconButton(onClick = onInfo) {
            Icon(Icons.Outlined.Info, stringResource(R.string.info), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
