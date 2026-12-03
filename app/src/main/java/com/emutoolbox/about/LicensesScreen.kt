package com.emutoolbox.about

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.emutoolbox.R
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.util.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One row on the Licences screen: a component and the text of the licence it ships under. */
data class LicenceEntry(val id: String, val name: String, val licenceName: String, val licenceText: String) {
    /** [licenceText] split at blank lines, for showing one paragraph per list item. */
    val paragraphs: List<String> by lazy {
        licenceText.split(Regex("""\r?\n\s*\r?\n""")).map { it.trimEnd() }.filter { it.isNotBlank() }
    }
}

/** EmuToolBox's own GPL-3.0 entry, first on the list. Its text is the repository's LICENSE, bundled at build time. */
private const val APP_ENTRY_ID = "emutoolbox"

/**
 * EmuToolBox first, then every bundled third-party library sorted by name. Everything comes from
 * resources generated at build time; nothing is fetched.
 */
fun loadLicenceEntries(context: Context): List<LicenceEntry> {
    val resources = context.resources
    val app = LicenceEntry(
        id = APP_ENTRY_ID,
        name = resources.getString(R.string.app_name),
        licenceName = resources.getString(R.string.licenses_app_licence),
        licenceText = resources.openRawResource(R.raw.emutoolbox_license).bufferedReader().use { it.readText() },
    )
    val libraries = Libs.Builder().withContext(context).build().libraries
        .map { library ->
            LicenceEntry(
                id = library.uniqueId,
                name = library.name,
                licenceName = library.licenses.joinToString { it.name },
                licenceText = library.licenses.joinToString("\n\n") { it.licenseContent ?: it.url ?: it.name },
            )
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    return listOf(app) + libraries
}

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val entries by produceState<List<LicenceEntry>?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) { loadLicenceEntries(context.applicationContext) }
    }
    LicensesContent(entries = entries, onBack = onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesContent(entries: List<LicenceEntry>?, onBack: () -> Unit) {
    // Expanded rows survive rotation; ids are plain strings, so the list saves into the state bundle.
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.licenses_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        if (entries == null) return@Scaffold
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("licences_list"),
        ) {
            entries.forEach { entry ->
                val isExpanded = entry.id in expanded
                item(key = entry.id) {
                    LicenceRow(
                        entry = entry,
                        onToggle = { expanded = if (isExpanded) expanded - entry.id else expanded + entry.id },
                    )
                }
                if (isExpanded) {
                    // One lazy item per paragraph: the GPL alone is 35 KB, too much for a single Text to lay out.
                    itemsIndexed(entry.paragraphs, key = { index, _ -> "${entry.id}#$index" }) { index, paragraph ->
                        Text(
                            paragraph,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .then(if (index == 0) Modifier.testTag("licence_text_${entry.id}") else Modifier),
                        )
                    }
                }
                item(key = "${entry.id}#divider") { HorizontalDivider() }
            }
        }
    }
}

@Composable
private fun LicenceRow(entry: LicenceEntry, onToggle: () -> Unit) {
    val toggleLabel = stringResource(R.string.licenses_expand, entry.name)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = toggleLabel, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("licence_${entry.id}"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(entry.name, style = MaterialTheme.typography.titleMedium)
        Text(entry.licenceName, style = MaterialTheme.typography.bodyMedium)
    }
}
