package com.emutoolbox.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emutoolbox.R
import com.emutoolbox.domain.CheckError
import com.emutoolbox.ui.theme.GameBoy
import com.emutoolbox.ui.theme.PrimaryActionButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun AppsScreen(
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetails: (Long) -> Unit,
    viewModel: AppsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AppsContent(
        state = state,
        onOpenDrawer = onOpenDrawer,
        onRefresh = viewModel::refresh,
        onOpenSettings = onOpenSettings,
        onOpenDetails = onOpenDetails,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsContent(
    state: AppsUiState,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetails: (Long) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.apps_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_drawer))
                    }
                },
                actions = {
                    RefreshButton(isRefreshing = state.isRefreshing, onRefresh = onRefresh)
                    UpdateCounter(count = state.updateCount, modifier = Modifier.padding(horizontal = 12.dp))
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> Unit
            state.panels.isEmpty() -> EmptyState(onOpenSettings, Modifier.padding(padding))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("panel_list"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.panels, key = { it.sourceId }) { panel ->
                    Panel(panel = panel, onOpenDetails = { onOpenDetails(panel.sourceId) })
                }
            }
        }
    }
}

@Composable
private fun RefreshButton(isRefreshing: Boolean, onRefresh: () -> Unit) {
    PrimaryActionButton(
        onClick = onRefresh,
        enabled = !isRefreshing,
        modifier = Modifier.testTag("refresh_button"),
    ) {
        if (isRefreshing) {
            val refreshing = stringResource(R.string.apps_refreshing)
            CircularProgressIndicator(
                // The button is disabled while refreshing, so follow its (disabled) content colour.
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .size(18.dp)
                    .testTag("refresh_progress")
                    .semantics { contentDescription = refreshing },
            )
        } else {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Text(
            text = stringResource(R.string.apps_refresh),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun UpdateCounter(count: Int, modifier: Modifier = Modifier) {
    val description = pluralStringResource(R.plurals.apps_update_count, count, count)
    val colors = MaterialTheme.colorScheme
    // No scheme role is free for the lettering blue, so read the palette directly (see GameBoy).
    Badge(
        containerColor = if (count > 0) GameBoy.ButtonLetterBlue else colors.surfaceVariant,
        contentColor = if (count > 0) GameBoy.White else colors.onSurfaceVariant,
        modifier = modifier
            .testTag("update_counter")
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun EmptyState(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.apps_empty),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        PrimaryActionButton(onClick = onOpenSettings, modifier = Modifier.padding(top = 16.dp)) {
            Text(stringResource(R.string.apps_open_settings))
        }
    }
}

@Composable
private fun Panel(panel: PanelUi, onOpenDetails: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("panel_${panel.sourceId}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = panel.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                panel.latestTag?.let {
                    Text(
                        text = stringResource(R.string.apps_new_version, it),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (panel.status != PanelStatus.NOT_CHECKED || panel.failure == null) {
                    StatusSign(panel.status)
                }
                panel.failure?.let { FailureSign(it) }
            }
            PrimaryActionButton(onClick = onOpenDetails, modifier = Modifier.padding(start = 12.dp)) {
                Text(stringResource(R.string.apps_details))
            }
        }
    }
}

@Composable
private fun StatusSign(status: PanelStatus) {
    val colors = MaterialTheme.colorScheme
    when (status) {
        PanelStatus.UPDATE_AVAILABLE ->
            Sign(Icons.Filled.Info, stringResource(R.string.sign_update_available), colors.primary)
        PanelStatus.UP_TO_DATE ->
            Sign(Icons.Filled.CheckCircle, stringResource(R.string.sign_up_to_date), colors.tertiary)
        PanelStatus.NOT_CHECKED ->
            Sign(Icons.Filled.Refresh, stringResource(R.string.sign_not_checked), colors.onSurfaceVariant)
    }
}

@Composable
private fun FailureSign(error: CheckError) {
    val reason = when (error) {
        CheckError.NoNetwork -> stringResource(R.string.reason_no_network)
        CheckError.NotFound -> stringResource(R.string.reason_not_found)
        CheckError.NoReleases -> stringResource(R.string.reason_no_releases)
        is CheckError.RateLimited -> error.resetAtMillis
            ?.let { stringResource(R.string.reason_rate_limited_until, formatTime(it)) }
            ?: stringResource(R.string.reason_rate_limited)
        is CheckError.Unknown -> error.httpCode
            ?.let { stringResource(R.string.reason_unknown_code, it) }
            ?: stringResource(R.string.reason_unknown)
    }
    Sign(Icons.Filled.Warning, stringResource(R.string.sign_check_failed, reason), MaterialTheme.colorScheme.error)
}

@Composable
private fun Sign(icon: ImageVector, text: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(text = text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
    }
}

private fun formatTime(epochMillis: Long): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
