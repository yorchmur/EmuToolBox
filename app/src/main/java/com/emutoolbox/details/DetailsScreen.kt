package com.emutoolbox.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.emutoolbox.R
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.ui.theme.PrimaryActionButton
import com.emutoolbox.ui.theme.SecondaryActionButton
import kotlinx.coroutines.launch

@Composable
fun DetailsScreen(
    onBack: () -> Unit,
    viewModel: DetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DetailsContent(
        state = state,
        onBack = dropUnlessResumed { onBack() },
        onDownload = { viewModel.download() },
        onChooseFile = { viewModel.download(it) },
        onDismissPicker = viewModel::dismissPicker,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsContent(
    state: DetailsUiState,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onChooseFile: (ReleaseAsset) -> Unit = {},
    onDismissPicker: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val urlLauncher = rememberUrlLauncher()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (state.isLoaded) {
                        Text(
                            text = stringResource(R.string.details_title, state.name),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (!state.isLoaded) return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VersionField(
                label = stringResource(R.string.details_previous_version),
                value = state.previousTag ?: stringResource(R.string.details_version_none),
                tag = "previous_version",
            )
            VersionField(
                label = stringResource(R.string.details_new_version),
                value = state.latestTag ?: stringResource(R.string.details_version_unknown),
                tag = "new_version",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryActionButton(
                    onClick = {
                        val url = state.webUrl ?: return@SecondaryActionButton
                        if (!urlLauncher.open(url)) {
                            scope.launch {
                                snackbarHostState.showSnackbar(resources.getString(R.string.details_no_browser))
                            }
                        }
                    },
                    enabled = state.webUrl != null,
                ) { Text(stringResource(R.string.details_web)) }
                PrimaryActionButton(
                    onClick = onDownload,
                    enabled = state.download is DownloadAvailability.Available ||
                        state.download is DownloadAvailability.Choose,
                ) { Text(stringResource(R.string.details_download)) }
            }
            when (val download = state.download) {
                DownloadAvailability.NoRelease -> Note(stringResource(R.string.details_no_release))
                is DownloadAvailability.NoFile -> Note(
                    stringResource(if (download.isDrivers) R.string.details_no_apk_or_zip else R.string.details_no_apk),
                )
                is DownloadAvailability.Available, is DownloadAvailability.Choose -> Unit
            }
            when (val message = state.downloadMessage) {
                is DownloadMessage.Started -> Note(stringResource(R.string.details_download_started, message.fileName))
                DownloadMessage.Failed -> Note(stringResource(R.string.details_download_failed), isError = true)
                null -> Unit
            }
        }
    }

    val choice = state.download as? DownloadAvailability.Choose
    if (state.pickerOpen && choice != null) {
        FileChoiceDialog(assets = choice.assets, onChoose = onChooseFile, onDismiss = onDismissPicker)
    }
}

/** Lists the release's files by name, in order; back, an outside tap or Cancel choose nothing. */
@Composable
private fun FileChoiceDialog(
    assets: List<ReleaseAsset>,
    onChoose: (ReleaseAsset) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.details_choose_file_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (asset in assets) {
                    Text(
                        text = asset.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { onChoose(asset) }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) { Text(stringResource(R.string.details_choose_file_dismiss)) }
        },
    )
}

@Composable
private fun VersionField(label: String, value: String, tag: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}.testTag(tag)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Note(text: String, isError: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
