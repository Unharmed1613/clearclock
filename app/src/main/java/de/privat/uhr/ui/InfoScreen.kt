package de.privat.uhr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.privat.uhr.R

// Links open in the browser, so the app itself still needs no internet permission.
private const val PRIVACY_URL = "https://clearclock.eu/privacy.html"

/** Pages of clearclock.eu, below the language folder in R.string.website_url. Same names as on clearnotes.eu. */
private val PAGES = listOf(
    R.string.help to "help.html",
    R.string.changelog to "changelog.html",
    R.string.recommend to "recommend.html",
    R.string.support to "support.html",
)
private val WEBSITES = listOf("clearclock.eu", "clearapps.eu")
private const val DEVELOPER_URL = "https://timogenzen.de"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    // openUri throws if no browser is installed.
    fun open(url: String) { runCatching { uriHandler.openUri(url) } }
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
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon()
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
            val websiteUrl = stringResource(R.string.website_url)
            FilledTonalButton(onClick = { open(websiteUrl + "feedback.html") }, modifier = Modifier.padding(bottom = 16.dp)) {
                Text(stringResource(R.string.feedback))
            }
            PAGES.forEach { (label, page) ->
                TextButton(onClick = { open(websiteUrl + page) }) { Text(stringResource(label), textAlign = TextAlign.Center) }
            }
            WEBSITES.forEach { site ->
                TextButton(onClick = { open("https://$site") }) { Text(site) }
            }
            TextButton(onClick = { open(PRIVACY_URL) }) { Text(stringResource(R.string.privacy_policy), textAlign = TextAlign.Center) }
            TextButton(onClick = { open(DEVELOPER_URL) }) { Text(stringResource(R.string.developed_by)) }
        }
    }
}

/** The launcher icon: painterResource cannot load adaptive icons, so the foreground sits on its white background (72 of 108 dp are visible). */
@Composable
private fun AppIcon() {
    Box(Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)).background(Color.White), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.requiredSize(144.dp))
    }
}
