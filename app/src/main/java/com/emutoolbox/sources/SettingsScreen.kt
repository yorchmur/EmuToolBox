package com.emutoolbox.sources

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emutoolbox.R
import com.emutoolbox.domain.formatTags
import com.emutoolbox.ui.theme.PrimaryActionButton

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
    SettingsContent(
        sources = sources,
        onOpenDrawer = onOpenDrawer,
        onAdd = onAdd,
        onEdit = onEdit,
        onDelete = viewModel::delete,
        account = account,
        signIn = signIn,
        onSignIn = viewModel::startSignIn,
        onSignOut = viewModel::signOut,
        onCloseSignIn = viewModel::closeSignIn,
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
) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_drawer))
                    }
                },
            )
        },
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
