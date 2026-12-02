package com.emutoolbox.updates

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emutoolbox.R
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.RepoHost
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
        onSelectTag = viewModel::selectTag,
        onToggleUpdatesOnly = viewModel::toggleUpdatesOnly,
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
    onSelectTag: (String?) -> Unit,
    onToggleUpdatesOnly: () -> Unit,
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
                    FilterButton(tags = state.availableTags, selected = state.selectedTag, onSelect = onSelectTag)
                    RefreshButton(isRefreshing = state.isRefreshing, onRefresh = onRefresh)
                    UpdateCounter(
                        count = state.updateCount,
                        active = state.updatesOnly,
                        onToggle = onToggleUpdatesOnly,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> Unit
            !state.hasAnyPanels -> EmptyState(onOpenSettings, Modifier.padding(padding))
            state.panels.isEmpty() -> NoMatchState(Modifier.padding(padding))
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
                state.selectedTag?.let { tag ->
                    item(key = "selected_tag") {
                        Text(
                            text = stringResource(R.string.apps_filter_tag, tag),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("selected_tag"),
                        )
                    }
                }
                items(state.panels, key = { it.sourceId }) { panel ->
                    Panel(panel = panel, onOpenDetails = { onOpenDetails(panel.sourceId) })
                }
            }
        }
    }
}

/**
 * Plain dark icon while "All" is chosen; filled Start/Select grey with a white icon while a tag is
 * selected, so the two states differ by fill and not only by colour.
 */
@Composable
private fun FilterButton(tags: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val description = selected
        ?.let { stringResource(R.string.apps_filtered_by, it) }
        ?: stringResource(R.string.apps_filter)
    val modifier = Modifier.testTag("filter_button")
    Box {
        if (selected == null) {
            IconButton(
                onClick = { expanded = true },
                colors = IconButtonDefaults.iconButtonColors(contentColor = colors.onSurface),
                modifier = modifier,
            ) {
                Icon(FilterListIcon, contentDescription = description)
            }
        } else {
            FilledIconButton(
                onClick = { expanded = true },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.secondary,
                    contentColor = colors.onSecondary,
                ),
                modifier = modifier,
            ) {
                Icon(FilterListIcon, contentDescription = description)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            FilterMenuItem(stringResource(R.string.apps_filter_all), current = selected == null) {
                expanded = false
                onSelect(null)
            }
            tags.forEach { tag ->
                FilterMenuItem(tag, current = tag == selected) {
                    expanded = false
                    onSelect(tag)
                }
            }
        }
    }
}

@Composable
private fun FilterMenuItem(text: String, current: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        leadingIcon = {
            if (current) {
                Icon(Icons.Filled.Check, contentDescription = null)
            } else {
                Spacer(Modifier.size(24.dp))
            }
        },
        modifier = Modifier.semantics { selected = current },
    )
}

/** The Material "filter list" icon, which is not in the core icon set. */
private val FilterListIcon: ImageVector by lazy {
    materialIcon(name = "Filled.FilterList") {
        materialPath {
            moveTo(10f, 18f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-4f)
            close()
            moveTo(3f, 6f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(18f)
            verticalLineToRelative(-2f)
            close()
            moveTo(6f, 13f)
            horizontalLineToRelative(12f)
            verticalLineToRelative(-2f)
            horizontalLineTo(6f)
            close()
        }
    }
}

@Composable
private fun RefreshButton(isRefreshing: Boolean, onRefresh: () -> Unit) {
    // 8dp off the end padding pays for the gap before the update counter, so the title still
    // fits on one line at 320dp.
    val direction = LocalLayoutDirection.current
    val padding = ButtonDefaults.ContentPadding
    PrimaryActionButton(
        onClick = onRefresh,
        enabled = !isRefreshing,
        modifier = Modifier.testTag("refresh_button"),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction) - 8.dp,
            bottom = padding.calculateBottomPadding(),
        ),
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

/**
 * A switch for the updates filter. While [active] it adds an ink ring outside the fill and a filter
 * icon before the number, so the state differs by shape; the fill follows [count] either way.
 */
@Composable
private fun UpdateCounter(count: Int, active: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val description = pluralStringResource(R.plurals.apps_update_count, count, count)
    val stateText = stringResource(if (active) R.string.apps_updates_filter_on else R.string.apps_updates_filter_off)
    val colors = MaterialTheme.colorScheme
    // No scheme role is free for the lettering blue, so read the palette directly (see GameBoy).
    val contentColor = if (count > 0) GameBoy.White else colors.onSurfaceVariant
    // Narrow padding keeps the title on one line at 320dp next to the filter button. While active,
    // the ring and icon take the room of the outer and digit padding instead of adding to it.
    val gap = if (active) 0.dp else 4.dp
    // No minimumInteractiveComponentSize: it would widen the layout and wrap the title at 320dp.
    // Compose still extends the clickable's touch area to 48dp around the badge.
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(horizontal = gap)
            .testTag("update_counter")
            .toggleable(value = active, role = Role.Switch, onValueChange = { onToggle() })
            .semantics {
                contentDescription = description
                stateDescription = stateText
            },
    ) {
        // The ring sits outside the fill so the fill samples in the badge's left padding stay true.
        val ring = if (active) Modifier.border(2.dp, GameBoy.Ink, CircleShape).padding(2.dp) else Modifier
        Box(ring) {
            Badge(
                containerColor = if (count > 0) GameBoy.ButtonLetterBlue else colors.surfaceVariant,
                contentColor = contentColor,
                modifier = Modifier.testTag("update_counter_badge"),
            ) {
                if (active) {
                    Icon(
                        FilterListIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp).testTag("update_counter_filter_icon"),
                    )
                }
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    // The description already says the number.
                    modifier = Modifier.padding(horizontal = gap, vertical = 2.dp).clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
private fun NoMatchState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.apps_no_match),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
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
                panel.failure?.let { FailureSign(it, panel.host) }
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
private fun FailureSign(error: CheckError, host: RepoHost) {
    val reason = when (error) {
        CheckError.NoNetwork -> stringResource(R.string.reason_no_network)
        CheckError.ServerUnreachable -> stringResource(R.string.reason_server_unreachable, host.domain)
        CheckError.NotFound -> stringResource(R.string.reason_not_found)
        CheckError.NoReleases -> stringResource(R.string.reason_no_releases)
        CheckError.OnlyPreReleases -> stringResource(R.string.reason_only_prereleases)
        is CheckError.RateLimited -> error.resetAtMillis
            ?.let { stringResource(R.string.reason_rate_limited_until, host.displayName, formatTime(it)) }
            ?: stringResource(R.string.reason_rate_limited, host.displayName)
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
