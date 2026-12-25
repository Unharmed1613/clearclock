package de.privat.uhr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.common.AppIcon
import de.privat.uhr.common.AppIcons

// Links open in the browser, so the app itself still needs no internet permission.
private const val PRIVACY_URL = "https://clearapps.eu/clearclock/privacy.html"

/** Pages of clearclock on clearapps.eu, below R.string.website_url. The contact page is shared by all clear apps (R.string.contact_url: English, German, Slovenian). */
private val PAGES = listOf(
    R.string.help to "help.html",
    R.string.changelog to "changelog.html",
    R.string.recommend to "recommend.html",
)
private val WEBSITES = listOf("clearapps.eu/clearclock", "clearapps.eu")
private const val DEVELOPER_URL = "https://timogenzen.de"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(onBack: () -> Unit) {
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState() // Above the return, so the page keeps its position after the licenses.
    if (showLicenses) {
        LicensesScreen(onBack = { showLicenses = false })
        return
    }
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    // openUri throws if no browser is installed.
    fun open(url: String) { runCatching { uriHandler.openUri(url) } }
    var icon by remember { mutableStateOf(AppIcons.current(context)) }
    var iconFailed by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.info)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding).padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconTile(icon, 96.dp)
            Text(
                stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                stringResource(R.string.version, version), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                stringResource(R.string.info_text), style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 24.dp),
            )
            AppIconPicker(
                selected = icon,
                failed = iconFailed,
                onSelect = { next ->
                    val before = icon
                    iconFailed = !AppIcons.set(context, next)
                    icon = AppIcons.current(context)
                    if (icon != before) runCatching { context.startActivity(AppIcons.reopenIntent(context, icon)) }
                },
            )
            val websiteUrl = stringResource(R.string.website_url)
            val contactUrl = stringResource(R.string.contact_url)
            FilledTonalButton(onClick = { open(contactUrl) }, modifier = Modifier.padding(bottom = 16.dp)) {
                Text(stringResource(R.string.feedback))
            }
            PAGES.forEach { (label, page) ->
                TextButton(onClick = { open(websiteUrl + page) }) { Text(stringResource(label), textAlign = TextAlign.Center) }
            }
            WEBSITES.forEach { site ->
                TextButton(onClick = { open("https://$site") }) { Text(site) }
            }
            TextButton(onClick = { open(PRIVACY_URL) }) { Text(stringResource(R.string.privacy_policy), textAlign = TextAlign.Center) }
            TextButton(onClick = { showLicenses = true }) { Text(stringResource(R.string.licenses), textAlign = TextAlign.Center) }
            TextButton(onClick = { open(DEVELOPER_URL) }) { Text(stringResource(R.string.developed_by)) }
        }
    }
}

/** App icon choice: one tile per icon, the chosen one framed. Switching changes the launcher entry (AppIcons). */
@Composable
private fun AppIconPicker(selected: AppIcon, failed: Boolean, onSelect: (AppIcon) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.app_icon), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcon.entries.forEach { option ->
                val chosen = option == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(option) })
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
