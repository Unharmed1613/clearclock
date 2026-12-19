package de.privat.uhr.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.privat.uhr.R

enum class LibraryLicense(val title: String, @RawRes val text: Int) {
    APACHE_2_0("Apache License 2.0", R.raw.license_apache_2_0),
    PROTOBUF("Protocol Buffers License (BSD 3-Clause)", R.raw.license_protobuf),
}

class Library(val name: String, val copyright: String, val license: LibraryLicense)

/**
 * Everything the release app ships (gradlew :app:dependencies --configuration releaseRuntimeClasspath), grouped by
 * project. Check it when a dependency is added: the license is in the POM or in META-INF of the library.
 */
val LIBRARIES = listOf(
    Library(
        "AndroidX: Activity, Compose, Core, DataStore, Lifecycle, Material 3, Room and others",
        "Copyright The Android Open Source Project", LibraryLicense.APACHE_2_0,
    ),
    Library("Guava ListenableFuture", "Copyright The Guava Authors", LibraryLicense.APACHE_2_0),
    Library("JSpecify", "Copyright The JSpecify Authors", LibraryLicense.APACHE_2_0),
    Library(
        "Kotlin, kotlinx.coroutines, kotlinx.serialization, AtomicFU, JetBrains annotations",
        "Copyright JetBrains s.r.o. and contributors", LibraryLicense.APACHE_2_0,
    ),
    Library("Okio", "Copyright Square, Inc.", LibraryLicense.APACHE_2_0),
    Library("Protocol Buffers (part of DataStore)", "Copyright 2008 Google Inc.", LibraryLicense.PROTOBUF),
)

/** Licenses of the libraries in the app, with the full texts: Apache 2.0 and BSD require passing them on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val resources = LocalResources.current
    val texts = remember(resources) {
        LibraryLicense.entries.map { license ->
            license to resources.openRawResource(license.text).bufferedReader().use { it.readText() }.trim().split("\n\n")
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.licenses)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        val direction = LocalLayoutDirection.current
        val intro = stringResource(R.string.licenses_intro)
        // Names and license texts are English, so they stay left to right in Arabic too.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = padding.calculateStartPadding(LayoutDirection.Ltr) + 24.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    end = padding.calculateEndPadding(LayoutDirection.Ltr) + 24.dp,
                    bottom = padding.calculateBottomPadding() + 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        Text(intro, Modifier.fillMaxWidth().padding(bottom = 8.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                items(LIBRARIES) { library ->
                    Column {
                        Text(library.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${library.copyright}\n${library.license.title}", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                texts.forEach { (license, paragraphs) ->
                    item {
                        Text(
                            license.title, style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 24.dp).semantics { heading() },
                        )
                    }
                    items(paragraphs) { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
