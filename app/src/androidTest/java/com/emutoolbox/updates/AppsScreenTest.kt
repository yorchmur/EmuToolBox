package com.emutoolbox.updates

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.emutoolbox.domain.CheckError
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

    private fun show(state: AppsUiState) = composeRule.setContent {
        EmuToolBoxTheme {
            AppsContent(
                state = state,
                onOpenDrawer = {},
                onRefresh = { refreshes++ },
                onOpenSettings = { openedSettings = true },
                onOpenDetails = { openedDetails = it },
            )
        }
    }

    private fun panel(
        id: Long,
        name: String,
        status: PanelStatus,
        latest: String? = "v1.19",
        failure: CheckError? = null,
    ) = PanelUi(id, name, latest, status, failure)

    private fun panelNode(id: Long, text: String) =
        composeRule.onNode(hasText(text) and hasParentPanel(id), useUnmergedTree = true)

    private fun hasParentPanel(id: Long) = hasAnyAncestor(hasTestTag("panel_$id"))

    /** Samples the fill inside the counter's left padding, away from the digit. */
    private fun assertCounterFill(expected: Color) {
        val image = composeRule.onNodeWithTag("update_counter").captureToImage()
        val x = with(composeRule.density) { 2.dp.roundToPx() }
        val actual = Color(image.asAndroidBitmap().getPixel(x, image.height / 2))
        val tolerance = 4 / 255f
        assertTrue(
            "counter fill $actual, expected $expected",
            abs(actual.red - expected.red) <= tolerance &&
                abs(actual.green - expected.green) <= tolerance &&
                abs(actual.blue - expected.blue) <= tolerance,
        )
    }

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
}
