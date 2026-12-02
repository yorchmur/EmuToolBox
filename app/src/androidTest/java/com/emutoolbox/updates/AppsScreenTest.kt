package com.emutoolbox.updates

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.RepoHost
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import com.emutoolbox.ui.theme.GameBoy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class AppsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private var refreshes = 0
    private var openedDetails: Long? = null
    private var openedSettings = false
    private val selectedTags = mutableListOf<String?>()
    private var toggles = 0

    private fun show(state: AppsUiState) = composeRule.setContent {
        EmuToolBoxTheme {
            AppsContent(
                state = state,
                onOpenDrawer = {},
                onRefresh = { refreshes++ },
                onSelectTag = { selectedTags += it },
                onToggleUpdatesOnly = { toggles++ },
                onOpenSettings = { openedSettings = true },
                onOpenDetails = { openedDetails = it },
            )
        }
    }

    /** Holds the updates filter itself and filters [all] the way the view model does. */
    private fun showToggling(all: List<PanelUi>, width: Dp = Dp.Unspecified) = composeRule.setContent {
        var updatesOnly by remember { mutableStateOf(false) }
        EmuToolBoxTheme {
            Box(Modifier.width(width)) {
                AppsContent(
                    state = AppsUiState(
                        panels = if (updatesOnly) all.filter { it.status == PanelStatus.UPDATE_AVAILABLE } else all,
                        isLoading = false,
                        hasAnyPanels = all.isNotEmpty(),
                        updatesOnly = updatesOnly,
                        updateCount = all.count { it.status == PanelStatus.UPDATE_AVAILABLE },
                    ),
                    onOpenDrawer = {},
                    onRefresh = {},
                    onSelectTag = {},
                    onToggleUpdatesOnly = { updatesOnly = !updatesOnly },
                    onOpenSettings = {},
                    onOpenDetails = {},
                )
            }
        }
    }

    private fun panel(
        id: Long,
        name: String,
        status: PanelStatus,
        latest: String? = "v1.19",
        failure: CheckError? = null,
        tags: List<String> = emptyList(),
        host: RepoHost = RepoHost.GITHUB,
    ) = PanelUi(id, name, latest, status, failure, tags, host)

    private fun panelNode(id: Long, text: String) =
        composeRule.onNode(hasText(text) and hasParentPanel(id), useUnmergedTree = true)

    private fun hasParentPanel(id: Long) = hasAnyAncestor(hasTestTag("panel_$id"))

    private val counterBadge get() = composeRule.onNodeWithTag("update_counter_badge", useUnmergedTree = true)

    private fun assertNear(what: String, actual: Color, expected: Color) {
        val tolerance = 4 / 255f
        assertTrue(
            "$what $actual, expected $expected",
            abs(actual.red - expected.red) <= tolerance &&
                abs(actual.green - expected.green) <= tolerance &&
                abs(actual.blue - expected.blue) <= tolerance,
        )
    }

    /** Samples the fill inside the counter badge's left padding, away from the digit and icon. */
    private fun assertCounterFill(expected: Color) {
        val image = counterBadge.captureToImage()
        val x = with(composeRule.density) { 2.dp.roundToPx() }
        assertNear("counter fill", Color(image.asAndroidBitmap().getPixel(x, image.height / 2)), expected)
    }

    /** Samples 1dp left of the badge's fill edge, where the active ring is drawn. */
    private fun assertCounterRing(expected: Color) {
        val image = composeRule.onRoot().captureToImage()
        val badge = counterBadge.fetchSemanticsNode().boundsInRoot
        val x = badge.left.toInt() - with(composeRule.density) { 1.dp.roundToPx() }
        assertNear("counter ring", Color(image.asAndroidBitmap().getPixel(x, badge.center.y.toInt())), expected)
    }

    private val filterIcon get() = composeRule.onNodeWithTag("update_counter_filter_icon", useUnmergedTree = true)

    private fun countState(updates: Int, active: Boolean) = AppsUiState(
        panels = List(updates) { panel(it + 1L, "App $it", PanelStatus.UPDATE_AVAILABLE) } +
            panel(99, "Dolphin", PanelStatus.UP_TO_DATE),
        isLoading = false,
        updatesOnly = active,
    )

    @Test
    fun counterShowsZero() {
        show(AppsUiState(panels = listOf(panel(1, "PPSSPP", PanelStatus.UP_TO_DATE)), isLoading = false))

        composeRule.onNodeWithTag("update_counter")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("0 updates available")
        composeRule.onNodeWithText("Refresh").assertIsDisplayed()
    }

    @Test
    fun counterShowsUpdates() {
        show(
            AppsUiState(
                panels = listOf(
                    panel(1, "PPSSPP", PanelStatus.UPDATE_AVAILABLE),
                    panel(2, "Dolphin", PanelStatus.UP_TO_DATE),
                    panel(3, "Citra", PanelStatus.UPDATE_AVAILABLE),
                    panel(4, "Lemuroid", PanelStatus.UP_TO_DATE),
                ),
                isLoading = false,
            ),
        )

        composeRule.onNodeWithTag("update_counter").assertContentDescriptionEquals("2 updates available")
    }

    @Test
    fun counterUsesSingularForOne() {
        show(AppsUiState(panels = listOf(panel(1, "PPSSPP", PanelStatus.UPDATE_AVAILABLE)), isLoading = false))

        composeRule.onNodeWithTag("update_counter").assertContentDescriptionEquals("1 update available")
    }

    @Test
    fun counterIsBlueWithUpdates() {
        show(
            AppsUiState(
                panels = listOf(
                    panel(1, "PPSSPP", PanelStatus.UPDATE_AVAILABLE),
                    panel(2, "Citra", PanelStatus.UPDATE_AVAILABLE),
                ),
                isLoading = false,
            ),
        )

        assertCounterFill(GameBoy.ButtonLetterBlue)
    }

    @Test
    fun counterIsFrameGreyAtZero() {
        show(AppsUiState(panels = listOf(panel(1, "PPSSPP", PanelStatus.UP_TO_DATE)), isLoading = false))

        assertCounterFill(GameBoy.Frame)
    }

    @Test
    fun eachSignHasText() {
        val reset = Instant.parse("2026-10-25T15:30:00Z").toEpochMilli()
        show(
            AppsUiState(
                panels = listOf(
                    panel(1, "PPSSPP", PanelStatus.UPDATE_AVAILABLE),
                    panel(2, "Dolphin", PanelStatus.UP_TO_DATE),
                    panel(3, "Missing", PanelStatus.NOT_CHECKED, latest = null, failure = CheckError.NotFound),
                    panel(4, "Offline", PanelStatus.UPDATE_AVAILABLE, failure = CheckError.NoNetwork),
                    panel(5, "Empty", PanelStatus.NOT_CHECKED, latest = null, failure = CheckError.NoReleases),
                    panel(6, "Limited", PanelStatus.NOT_CHECKED, latest = null, failure = CheckError.RateLimited(reset)),
                    panel(7, "Beta", PanelStatus.NOT_CHECKED, latest = null, failure = CheckError.OnlyPreReleases),
                ),
                isLoading = false,
            ),
        )
        val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .format(Instant.ofEpochMilli(reset).atZone(ZoneId.systemDefault()))

        panelNode(1, "PPSSPP").assertExists()
        panelNode(1, "Update available").assertExists()
        panelNode(1, "New version: v1.19").assertExists()
        panelNode(2, "Up to date").assertExists()
        panelNode(3, "Check failed: repository not found").assertExists()
        panelNode(4, "Update available").assertExists()
        panelNode(4, "Check failed: no network").assertExists()
        panelNode(5, "Check failed: no releases").assertExists()
        panelNode(6, "Check failed: GitHub limit reached, try again after $time").assertExists()
        panelNode(7, "Check failed: only pre-releases (turn on Include pre-releases in Settings)").assertExists()
    }

    @Test
    fun edenPanelsNameTheirServer() {
        val eden = RepoHost.EDEN
        val notChecked = PanelStatus.NOT_CHECKED
        val reset = Instant.parse("2026-10-25T15:30:00Z").toEpochMilli()
        show(
            AppsUiState(
                panels = listOf(
                    panel(1, "Eden", PanelStatus.UPDATE_AVAILABLE, failure = CheckError.ServerUnreachable, host = eden),
                    panel(2, "Eden Nightly", notChecked, latest = null, failure = CheckError.RateLimited(reset), host = eden),
                    panel(3, "Eden Beta", notChecked, latest = null, failure = CheckError.RateLimited(null), host = eden),
                    panel(4, "PPSSPP", PanelStatus.UP_TO_DATE, failure = CheckError.NoNetwork),
                ),
                isLoading = false,
            ),
        )
        val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .format(Instant.ofEpochMilli(reset).atZone(ZoneId.systemDefault()))

        panelNode(1, "Check failed: Couldn't reach git.eden-emu.dev").assertExists()
        panelNode(1, "New version: v1.19").assertExists()
        panelNode(2, "Check failed: git.eden-emu.dev limit reached, try again after $time").assertExists()
        panelNode(3, "Check failed: git.eden-emu.dev limit reached").assertExists()
        for (id in listOf(2L, 3L)) {
            composeRule.onNode(hasText("GitHub", substring = true) and hasParentPanel(id), useUnmergedTree = true)
                .assertDoesNotExist()
        }
        panelNode(4, "Check failed: no network").assertExists()
    }

    @Test
    fun detailsButtonOpensThatPanel() {
        show(
            AppsUiState(
                panels = listOf(panel(1, "PPSSPP", PanelStatus.UP_TO_DATE), panel(2, "Dolphin", PanelStatus.UP_TO_DATE)),
                isLoading = false,
            ),
        )

        composeRule.onNode(hasText("Details") and hasParentPanel(2)).performClick()

        assertEquals(2L, openedDetails)
    }

    @Test
    fun emptyStatePointsToSettings() {
        show(AppsUiState(panels = emptyList(), isLoading = false))

        composeRule.onNodeWithText("No apps yet. Add a source in Settings, then tap Refresh.").assertIsDisplayed()
        composeRule.onNodeWithText("Open Settings").performClick()
        assertEquals(true, openedSettings)
        composeRule.onNodeWithTag("update_counter").assertContentDescriptionEquals("0 updates available")
    }

    @Test
    fun refreshShowsProgressAndIgnoresTapsWhileRunning() {
        show(AppsUiState(panels = emptyList(), isRefreshing = true, isLoading = false))

        composeRule.onNodeWithTag("refresh_progress", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("refresh_button").assertIsNotEnabled().performClick()
        assertEquals(0, refreshes)
    }

    @Test
    fun refreshTapCallsRefresh() {
        show(AppsUiState(panels = emptyList(), isLoading = false))

        composeRule.onNodeWithTag("refresh_button").performClick()

        assertEquals(1, refreshes)
    }

    private val filterButton get() = composeRule.onNodeWithTag("filter_button")

    private fun taggedState(selected: String? = null) = AppsUiState(
        panels = listOf(
            panel(1, "PPSSPP", PanelStatus.UP_TO_DATE, tags = listOf("Sony")),
            panel(2, "Dolphin", PanelStatus.UP_TO_DATE, tags = listOf("Nintendo")),
        ).filter { selected == null || selected in it.tags },
        isLoading = false,
        availableTags = listOf("Nintendo", "Sony"),
        selectedTag = selected,
        hasAnyPanels = true,
    )

    private fun assertTouchTargetIs48dp() {
        val touch = filterButton.fetchSemanticsNode().touchBoundsInRoot
        val min = with(composeRule.density) { 48.dp.toPx() } - 1
        assertTrue("touch target ${touch.width}x${touch.height}px is at least 48dp", touch.width >= min && touch.height >= min)
    }

    /** Samples the button 8dp in from its left edge: inside the 40dp fill, outside the icon. */
    private fun assertFilterFill(expected: Color) {
        val image = filterButton.captureToImage()
        val x = with(composeRule.density) { 8.dp.roundToPx() }
        val actual = Color(image.asAndroidBitmap().getPixel(x, image.height / 2))
        val tolerance = 4 / 255f
        assertTrue(
            "filter fill $actual, expected $expected",
            abs(actual.red - expected.red) <= tolerance &&
                abs(actual.green - expected.green) <= tolerance &&
                abs(actual.blue - expected.blue) <= tolerance,
        )
    }

    @Test
    fun filterButtonIsLeftOfRefresh() {
        show(taggedState())

        val filter = filterButton.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val refresh = composeRule.onNodeWithTag("refresh_button").fetchSemanticsNode().boundsInRoot
        val counter = composeRule.onNodeWithTag("update_counter").fetchSemanticsNode().boundsInRoot
        assertTrue("filter is left of Refresh", filter.right <= refresh.left)
        assertTrue("Refresh is left of the counter", refresh.right <= counter.left)
        assertTouchTargetIs48dp()
    }

    @Test
    fun activeFilterKeepsA48dpTouchTarget() {
        show(taggedState(selected = "Sony"))

        assertTouchTargetIs48dp()
    }

    @Test
    fun inactiveFilterIsUnfilledAndNamedFilterByTag() {
        show(taggedState())

        filterButton.assertContentDescriptionEquals("Filter by tag")
        assertFilterFill(GameBoy.Body)
        composeRule.onNodeWithTag("selected_tag").assertDoesNotExist()
    }

    @Test
    fun activeFilterIsFilledGreyAndShowsTagLine() {
        show(taggedState(selected = "Sony"))

        filterButton.assertContentDescriptionEquals("Filtered by Sony")
        assertFilterFill(GameBoy.StartSelectGrey)
        val line = composeRule.onNodeWithText("Tag: Sony").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val panel = composeRule.onNodeWithTag("panel_1").fetchSemanticsNode().boundsInRoot
        assertTrue("tag line is above the panels", line.bottom <= panel.top)
        composeRule.onNodeWithTag("panel_2").assertDoesNotExist()
    }

    @Test
    fun menuListsAllFirstThenTagsWithTheCurrentChoiceMarked() {
        show(taggedState(selected = "Sony"))

        filterButton.performClick()

        val all = composeRule.onNode(hasText("All") and hasClickAction()).assertIsDisplayed()
        val nintendo = composeRule.onNode(hasText("Nintendo") and hasClickAction()).assertIsDisplayed()
        val sony = composeRule.onNode(hasText("Sony") and hasClickAction()).assertIsSelected()
        all.assertIsNotSelected()
        nintendo.assertIsNotSelected()
        val allTop = all.fetchSemanticsNode().boundsInRoot.top
        val nintendoTop = nintendo.fetchSemanticsNode().boundsInRoot.top
        assertTrue("All first, then alphabetical", allTop < nintendoTop && nintendoTop < sony.fetchSemanticsNode().boundsInRoot.top)

        all.performClick()

        assertEquals(listOf<String?>(null), selectedTags)
        composeRule.onNode(hasText("Nintendo") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun menuWithoutTagsShowsOnlyAll() {
        show(AppsUiState(panels = listOf(panel(1, "PPSSPP", PanelStatus.UP_TO_DATE)), isLoading = false))

        filterButton.performClick()

        composeRule.onNode(hasText("All") and hasClickAction()).assertIsSelected()
        composeRule.onNode(hasText("Sony") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun choosingATagReportsIt() {
        show(taggedState())

        filterButton.performClick()
        composeRule.onNode(hasText("Nintendo") and hasClickAction()).performClick()

        assertEquals(listOf<String?>("Nintendo"), selectedTags)
    }

    @Test
    fun noMatchMessageReplacesTheSettingsEmptyState() {
        show(AppsUiState(panels = emptyList(), isLoading = false, hasAnyPanels = true))

        composeRule.onNodeWithText("No apps match the filter.").assertIsDisplayed()
        composeRule.onNodeWithText("Open Settings").assertDoesNotExist()
        composeRule.onNodeWithText("No apps yet. Add a source in Settings, then tap Refresh.").assertDoesNotExist()
    }

    private val fourPanels = listOf(
        panel(1, "PPSSPP", PanelStatus.UPDATE_AVAILABLE),
        panel(2, "Dolphin", PanelStatus.UP_TO_DATE),
        panel(3, "Citra", PanelStatus.UPDATE_AVAILABLE),
        panel(4, "Lemuroid", PanelStatus.NOT_CHECKED, latest = null),
    )

    private fun assertPanels(vararg shown: Long) {
        (1L..4L).forEach { id ->
            val node = composeRule.onNodeWithTag("panel_$id")
            if (id in shown) node.assertExists() else node.assertDoesNotExist()
        }
    }

    @Test
    fun counterTapTogglesThePanelList() {
        showToggling(fourPanels)
        composeRule.onNodeWithTag("update_counter").assertIsOff()

        composeRule.onNodeWithTag("update_counter").performClick()

        assertPanels(1, 3)
        composeRule.onNodeWithTag("update_counter")
            .assertIsOn()
            .assertContentDescriptionEquals("2 updates available")

        composeRule.onNodeWithTag("update_counter").performClick()

        assertPanels(1, 2, 3, 4)
        composeRule.onNodeWithTag("update_counter").assertIsOff()
    }

    private fun assertGapBeforeCounterIsAtLeast8dp() {
        val refresh = composeRule.onNodeWithTag("refresh_button").fetchSemanticsNode().boundsInRoot
        val counter = composeRule.onNodeWithTag("update_counter").fetchSemanticsNode().boundsInRoot
        val gap = counter.left - refresh.right
        val min = with(composeRule.density) { 8.dp.toPx() } - 1
        assertTrue("gap ${gap}px before the counter is at least 8dp", gap >= min)
    }

    @Test
    fun counterStandsApartFromRefreshInBothStates() {
        showToggling(fourPanels)
        assertGapBeforeCounterIsAtLeast8dp()

        composeRule.onNodeWithTag("update_counter").performClick()

        composeRule.onNodeWithTag("update_counter").assertIsOn()
        assertGapBeforeCounterIsAtLeast8dp()
    }

    private fun assertTitleOnOneLine() {
        val node = composeRule.onNodeWithText("Apps").fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertEquals(1, results.single().lineCount)
    }

    private fun assertTitleFitsAt320dpInBothStates(all: List<PanelUi>) {
        showToggling(all, width = 320.dp)
        assertTitleOnOneLine()

        composeRule.onNodeWithTag("update_counter").performClick()

        composeRule.onNodeWithTag("update_counter").assertIsOn()
        assertTitleOnOneLine()
    }

    @Test
    fun titleFitsAt320dpWithUpdates() = assertTitleFitsAt320dpInBothStates(fourPanels)

    @Test
    fun titleFitsAt320dpAtZero() =
        assertTitleFitsAt320dpInBothStates(listOf(panel(1, "PPSSPP", PanelStatus.UP_TO_DATE)))

    @Test
    fun counterIsASwitchNamedByItsCount() {
        show(countState(updates = 2, active = false))

        composeRule.onNodeWithTag("update_counter")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Showing all apps"))
            .assertContentDescriptionEquals("2 updates available")
            .assertIsOff()
            .performClick()

        assertEquals(1, toggles)
    }

    @Test
    fun counterIsTappableAtZero() {
        show(countState(updates = 0, active = true))

        composeRule.onNodeWithTag("update_counter")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Showing only updates"))
            .assertIsOn()
            .performClick()

        assertEquals(1, toggles)
    }

    @Test
    fun counterHasA48dpTouchTarget() {
        show(countState(updates = 0, active = false))

        val touch = composeRule.onNodeWithTag("update_counter").fetchSemanticsNode().touchBoundsInRoot
        val min = with(composeRule.density) { 48.dp.toPx() } - 1
        assertTrue("touch target ${touch.width}x${touch.height}px is at least 48dp", touch.width >= min && touch.height >= min)
    }

    @Test
    fun activeCounterWithUpdatesKeepsBlueFillAndAddsRingAndIcon() {
        show(countState(updates = 2, active = true))

        assertCounterFill(GameBoy.ButtonLetterBlue)
        assertCounterRing(GameBoy.Ink)
        filterIcon.assertExists()
    }

    @Test
    fun activeCounterAtZeroKeepsGreyFillAndAddsRingAndIcon() {
        show(countState(updates = 0, active = true))

        assertCounterFill(GameBoy.Frame)
        assertCounterRing(GameBoy.Ink)
        filterIcon.assertExists()
    }

    @Test
    fun inactiveCounterHasNoRingOrIcon() {
        show(countState(updates = 2, active = false))

        assertCounterRing(GameBoy.Body)
        filterIcon.assertDoesNotExist()
    }

    @Test
    fun inactiveCounterAtZeroHasNoRingOrIcon() {
        show(countState(updates = 0, active = false))

        assertCounterRing(GameBoy.Body)
        filterIcon.assertDoesNotExist()
    }
}
