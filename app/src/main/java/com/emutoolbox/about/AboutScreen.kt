package com.emutoolbox.about

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.emutoolbox.BuildConfig
import com.emutoolbox.R
import com.emutoolbox.details.rememberUrlLauncher
import com.emutoolbox.ui.theme.SecondaryActionButton
import kotlinx.coroutines.launch

/** Everything About shows about the installed build. Only build constants and [Build]; nothing sensitive. */
data class AboutInfo(
    val versionName: String,
    val versionCode: Int,
    val commit: String,
    val buildType: String,
    val lastUpdateYear: Int,
    val copyLine: String,
)

/** The running build's [AboutInfo]. Reads no account, credential or network state. */
fun currentAboutInfo(): AboutInfo = AboutInfo(
    versionName = BuildConfig.VERSION_NAME,
    versionCode = BuildConfig.VERSION_CODE,
    commit = BuildConfig.GIT_COMMIT,
    buildType = BuildConfig.BUILD_TYPE,
    lastUpdateYear = BuildConfig.LAST_UPDATE_YEAR,
    copyLine = buildDetailsLine(
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        commit = BuildConfig.GIT_COMMIT,
        buildType = BuildConfig.BUILD_TYPE,
        androidRelease = Build.VERSION.RELEASE.orEmpty(),
        sdkInt = Build.VERSION.SDK_INT,
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
    ),
)

@Composable
fun AboutScreen(onOpenDrawer: () -> Unit, onOpenLicenses: () -> Unit) {
    val info = remember { currentAboutInfo() }
    AboutContent(info = info, onOpenDrawer = onOpenDrawer, onOpenLicenses = onOpenLicenses)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AboutContent(info: AboutInfo, onOpenDrawer: () -> Unit, onOpenLicenses: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val urlLauncher = rememberUrlLauncher()
    val technologies = stringArrayResource(R.array.about_technologies)

    val openLink: (String) -> Unit = { url ->
        if (!urlLauncher.open(url)) {
            scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.details_no_browser)) }
        }
    }
    val copy: () -> Unit = {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(resources.getString(R.string.about_clip_label), info.copyLine))
        // Android 13 and later confirm clipboard writes themselves; a second message would duplicate it.
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.about_copied)) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_drawer))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("about_content"),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Section(tag = "about_header") {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.about_version, info.versionName))
                Text(stringResource(R.string.about_last_updated, info.lastUpdateYear))
            }
            Section(tag = "about_build", heading = stringResource(R.string.about_build_details_heading)) {
                Text(stringResource(R.string.about_version_code, info.versionCode))
                Text(stringResource(R.string.about_commit, info.commit))
                Text(stringResource(R.string.about_build_type, info.buildType))
                val copyDescription = stringResource(R.string.about_copy_description)
                SecondaryActionButton(
                    onClick = copy,
                    modifier = Modifier.semantics { contentDescription = copyDescription },
                ) { Text(stringResource(R.string.about_copy)) }
            }
            Section(tag = "about_links", heading = stringResource(R.string.about_links_heading)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SecondaryActionButton(onClick = { openLink(AboutLinks.SOURCE_CODE) }) {
                        Text(stringResource(R.string.about_link_source))
                    }
                    SecondaryActionButton(onClick = { openLink(AboutLinks.ISSUES) }) {
                        Text(stringResource(R.string.about_link_issues))
                    }
                    SecondaryActionButton(onClick = { openLink(AboutLinks.RELEASES) }) {
                        Text(stringResource(R.string.about_link_releases))
                    }
                }
            }
            Section(tag = "about_technologies", heading = stringResource(R.string.about_technologies_heading)) {
                technologies.forEach { Text("• $it") }
            }
            Section(tag = "about_licence", heading = stringResource(R.string.about_licence_heading)) {
                Text(stringResource(R.string.about_copyright))
                Text(stringResource(R.string.about_licence_free_software))
                Text(stringResource(R.string.about_licence_no_warranty))
                Text(stringResource(R.string.about_licence_read))
                SecondaryActionButton(onClick = onOpenLicenses) {
                    Text(stringResource(R.string.about_open_source_licences))
                }
            }
            Section(tag = "about_privacy", heading = stringResource(R.string.about_privacy_heading)) {
                Text(stringResource(R.string.about_privacy_hosts))
                Text(stringResource(R.string.about_privacy_downloads))
                Text(stringResource(R.string.about_privacy_token))
                Text(stringResource(R.string.about_privacy_sources))
            }
            Section(tag = "about_disclaimer", heading = stringResource(R.string.about_disclaimer_heading)) {
                Text(stringResource(R.string.about_disclaimer))
            }
        }
    }
}

@Composable
private fun Section(tag: String, heading: String? = null, content: @Composable () -> Unit) {
    Column(modifier = Modifier.testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (heading != null) Text(heading, style = MaterialTheme.typography.titleMedium)
        content()
    }
}
