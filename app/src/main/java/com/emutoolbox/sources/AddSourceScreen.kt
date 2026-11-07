package com.emutoolbox.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.emutoolbox.R
import com.emutoolbox.ui.theme.PrimaryActionButton
import com.emutoolbox.ui.theme.SecondaryActionButton
import com.emutoolbox.ui.theme.gameBoyTextFieldColors

@Composable
fun AddSourceScreen(
    onClose: () -> Unit,
    viewModel: AddSourceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) close()
    }
    AddSourceContent(
        state = state,
        onNameChange = viewModel::onNameChange,
        onSourceChange = viewModel::onSourceChange,
        onTagsChange = viewModel::onTagsChange,
        onIncludePrereleasesChange = viewModel::onIncludePrereleasesChange,
        onAccept = viewModel::accept,
        onCancel = dropUnlessResumed { onClose() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSourceContent(
    state: AddSourceUiState,
    onNameChange: (String) -> Unit,
    onSourceChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onIncludePrereleasesChange: (Boolean) -> Unit,
    onAccept: () -> Unit,
    onCancel: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isEdit) R.string.edit_source_title else R.string.add_source_title))
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.add_source_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                colors = gameBoyTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("name_field"),
            )
            val error = when (state.sourceError) {
                SourceFieldError.INVALID_URL -> stringResource(R.string.add_source_error_invalid)
                SourceFieldError.DUPLICATE -> stringResource(R.string.add_source_error_duplicate)
                null -> null
            }
            OutlinedTextField(
                value = state.source,
                onValueChange = onSourceChange,
                label = { Text(stringResource(R.string.add_source_source)) },
                placeholder = { Text(stringResource(R.string.add_source_source_hint)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                colors = gameBoyTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("source_field"),
            )
            OutlinedTextField(
                value = state.tags,
                onValueChange = onTagsChange,
                label = { Text(stringResource(R.string.add_source_tags)) },
                singleLine = true,
                isError = state.tagsError,
                supportingText = {
                    Text(
                        if (state.tagsError) {
                            stringResource(R.string.add_source_error_tags)
                        } else {
                            stringResource(R.string.add_source_tags_hint)
                        },
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = gameBoyTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("tags_field"),
            )
            IncludePrereleasesRow(checked = state.includePrereleases, onCheckedChange = onIncludePrereleasesChange)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, alignment = Alignment.End),
            ) {
                SecondaryActionButton(onClick = onCancel) { Text(stringResource(R.string.add_source_cancel)) }
                PrimaryActionButton(onClick = onAccept, enabled = state.canAccept) {
                    Text(stringResource(R.string.add_source_accept))
                }
            }
        }
    }
}

/** The whole row toggles, so TalkBack reads the label and the state once. */
@Composable
private fun IncludePrereleasesRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .testTag("prereleases_switch"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.add_source_prereleases), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.add_source_prereleases_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
