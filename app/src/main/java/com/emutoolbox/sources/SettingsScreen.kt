package com.emutoolbox.sources

import android.content.ActivityNotFoundException
import android.content.res.Resources
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.emutoolbox.R
import com.emutoolbox.domain.MAX_IMPORT_BYTES
import com.emutoolbox.domain.MAX_IMPORT_SOURCES
import com.emutoolbox.domain.formatTags
import com.emutoolbox.ui.theme.PrimaryActionButton
import kotlinx.coroutines.launch

private val IconButtonWidth = 48.dp

/** Edit and delete buttons. */
private val TrailingColumnWidth = IconButtonWidth * 2

@Composable
fun SettingsScreen(
    onOpenDrawer: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val signIn by viewModel.signIn.collectAsStateWithLifecycle()
    val raAccount by viewModel.raAccount.collectAsStateWithLifecycle()
    val raSignIn by viewModel.raSignIn.collectAsStateWithLifecycle()
    val canExport by viewModel.canExport.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        // Only while started, so a result that arrives in the background waits in the channel instead of timing out unseen.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.messages.collect { snackbarHostState.showSnackbar(settingsMessageText(resources, it)) }
        }
    }

    // A null URI means the picker was cancelled: nothing is written, read or shown.
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(SOURCES_MIME_TYPE)) { uri ->
        if (uri != null) viewModel.export(uri.toString())
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(uri.toString())
    }

    SettingsContent(
        sources = sources,
        canExport = canExport,
        onExport = {
            try {
                exportLauncher.launch(viewModel.suggestedExportName())
            } catch (_: ActivityNotFoundException) {
                scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.settings_export_failed)) }
            }
        },
        onImport = {
            try {
                importLauncher.launch(IMPORT_MIME_TYPES)
            } catch (_: ActivityNotFoundException) {
                scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.settings_import_failed)) }
            }
        },
        snackbarHostState = snackbarHostState,
        onOpenDrawer = onOpenDrawer,
        onAdd = onAdd,
        onEdit = onEdit,
        onDelete = viewModel::delete,
        account = account,
        signIn = signIn,
        onSignIn = viewModel::startSignIn,
        onSignOut = viewModel::signOut,
        onCloseSignIn = viewModel::closeSignIn,
        raAccount = raAccount,
        raSignIn = raSignIn,
        onOpenRaSignIn = viewModel::openRaSignIn,
        onRaUsernameChange = viewModel::updateRaUsername,
        onRaApiKeyChange = viewModel::updateRaApiKey,
        onSubmitRaSignIn = viewModel::submitRaSignIn,
        onCloseRaSignIn = viewModel::closeRaSignIn,
        onSignOutRa = viewModel::signOutRa,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    sources: List<SourceRow>?,
    onOpenDrawer: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    account: AccountUiState = AccountUiState(signInAvailable = false),
    signIn: SignInUiState = SignInUiState.Idle,
    onSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onCloseSignIn: () -> Unit = {},
    raAccount: RaAccountUiState = RaAccountUiState(),
    raSignIn: RaSignInUiState = RaSignInUiState(),
    onOpenRaSignIn: () -> Unit = {},
    onRaUsernameChange: (String) -> Unit = {},
    onRaApiKeyChange: (String) -> Unit = {},
    onSubmitRaSignIn: () -> Unit = {},
    onCloseRaSignIn: () -> Unit = {},
    onSignOutRa: () -> Unit = {},
    canExport: Boolean = !sources.isNullOrEmpty(),
    onExport: () -> Unit = {},
    onImport: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var menuExpanded by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_drawer))
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.settings_more_options))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_export_sources)) },
                                onClick = {
                                    menuExpanded = false
                                    onExport()
                                },
                                enabled = canExport,
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_import_sources)) },
                                onClick = {
                                    menuExpanded = false
                                    onImport()
                                },
                            )
                        }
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
                .padding(horizontal = 16.dp),
        ) {
            GitHubAccountSection(
                account = account,
                onSignIn = onSignIn,
                onSignOut = onSignOut,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            HorizontalDivider(Modifier.padding(bottom = 8.dp))
            RetroAchievementsAccountSection(
                account = raAccount,
                onSignIn = onOpenRaSignIn,
                onSignOut = onSignOutRa,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            HorizontalDivider(Modifier.padding(bottom = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PrimaryActionButton(onClick = onAdd, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.settings_add))
                }
            }
            SourceTableRow(
                name = stringResource(R.string.settings_column_name),
                source = stringResource(R.string.settings_column_source),
                header = true,
            ) { Spacer(Modifier.width(TrailingColumnWidth)) }
            HorizontalDivider()
            when {
                sources == null -> Unit
                sources.isEmpty() -> Text(
                    text = stringResource(R.string.settings_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
                else -> LazyColumn(Modifier.testTag("source_list")) {
                    items(sources, key = { it.id }) { row ->
                        SourceTableRow(name = row.name, source = row.url, header = false, tags = row.tags) {
                            Row {
                                IconButton(onClick = { onEdit(row.id) }, modifier = Modifier.width(IconButtonWidth)) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = stringResource(R.string.settings_edit_source, row.name),
                                    )
                                }
                                IconButton(onClick = { pendingDeleteId = row.id }, modifier = Modifier.width(IconButtonWidth)) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.settings_delete_source, row.name),
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    GitHubSignInDialog(state = signIn, onRetry = onSignIn, onClose = onCloseSignIn)
    RetroAchievementsSignInDialog(
        state = raSignIn,
        onUsernameChange = onRaUsernameChange,
        onApiKeyChange = onRaApiKeyChange,
        onSubmit = onSubmitRaSignIn,
        onClose = onCloseRaSignIn,
    )

    val pending = pendingDeleteId?.let { id -> sources?.firstOrNull { it.id == id } }
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.settings_delete_title)) },
            text = { Text(stringResource(R.string.settings_delete_message, pending.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(pending.id)
                        pendingDeleteId = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                ) { Text(stringResource(R.string.settings_delete_confirm)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteId = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                ) {
                    Text(stringResource(R.string.settings_delete_dismiss))
                }
            },
        )
    }
}

@Composable
private fun SourceTableRow(
    name: String,
    source: String,
    header: Boolean,
    tags: List<String> = emptyList(),
    trailing: @Composable () -> Unit,
) {
    val style = if (header) {
        MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    } else {
        MaterialTheme.typography.bodyMedium
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (header) 12.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = name,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tags.isNotEmpty()) {
                Text(
                    text = formatTags(tags),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("source_tags"),
                )
            }
        }
        Text(
            text = source,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(2f),
        )
        trailing()
    }
}

private const val SOURCES_MIME_TYPE = "application/json"

/** Many file providers report `.json` files as plain text or octet-stream; the content is validated anyway. */
private val IMPORT_MIME_TYPES = arrayOf(SOURCES_MIME_TYPE, "text/plain", "application/octet-stream")

/** The snackbar text for [message]. Internal so instrumented tests can check it with real resources. */
internal fun settingsMessageText(resources: Resources, message: SettingsMessage): String = when (message) {
    is SettingsMessage.Exported -> resources.getQuantityString(R.plurals.settings_exported, message.count, message.count)
    SettingsMessage.ExportFailed -> resources.getString(R.string.settings_export_failed)
    is SettingsMessage.Imported -> importSummary(resources, message)
    SettingsMessage.ImportFailed -> resources.getString(R.string.settings_import_failed)
    SettingsMessage.InvalidFile -> resources.getString(R.string.settings_import_invalid_file)
    SettingsMessage.NewerVersion -> resources.getString(R.string.settings_import_newer_version)
    SettingsMessage.FileTooLarge -> resources.getString(R.string.settings_import_too_large, MAX_IMPORT_BYTES / (1024 * 1024))
    SettingsMessage.TooManySources -> resources.getString(R.string.settings_import_too_many, MAX_IMPORT_SOURCES)
}

/** The added count is always shown; the already-saved and invalid counts only when they are not zero. */
private fun importSummary(resources: Resources, message: SettingsMessage.Imported): String {
    val parts = mutableListOf(resources.getQuantityString(R.plurals.settings_import_added, message.added, message.added))
    if (message.alreadySaved > 0) {
        parts += resources.getQuantityString(R.plurals.settings_import_already_saved, message.alreadySaved, message.alreadySaved)
    }
    if (message.invalid > 0) {
        parts += resources.getQuantityString(R.plurals.settings_import_invalid, message.invalid, message.invalid)
    }
    return parts.joinToString(resources.getString(R.string.settings_import_summary_separator))
}
