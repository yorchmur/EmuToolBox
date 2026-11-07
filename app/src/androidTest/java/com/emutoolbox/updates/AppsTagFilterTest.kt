package com.emutoolbox.updates

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.emutoolbox.MainActivity
import com.emutoolbox.sources.AddSourceResult
import com.emutoolbox.sources.SourceRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

/** The tag filter against the real view model and an in-memory database. */
@HiltAndroidTest
class AppsTagFilterTest {
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var repository: SourceRepository

    @Inject lateinit var refresh: RefreshUseCase

    private var ppsspp = 0L
    private var dolphin = 0L
    private var citra = 0L

    @Before
    fun setUp() {
        hiltRule.inject()
        runBlocking {
            ppsspp = (repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony, PSP") as AddSourceResult.Added).id
            dolphin = (repository.add("Dolphin", "https://github.com/dolphin-emu/dolphin", "Nintendo") as AddSourceResult.Added).id
            citra = (repository.add("Citra", "https://github.com/citra-emu/citra", "nintendo") as AddSourceResult.Added).id
            refresh()
        }
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag("panel_$citra")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun choose(entry: String) {
        composeRule.onNodeWithTag("filter_button").performClick()
        composeRule.onNode(hasText(entry) and hasClickAction()).performClick()
        composeRule.waitForIdle()
    }

    private fun assertPanels(vararg shown: Long) {
        listOf(ppsspp, dolphin, citra).forEach { id ->
            val node = composeRule.onNodeWithTag("panel_$id")
            if (id in shown) node.assertExists() else node.assertDoesNotExist()
        }
    }

    @Test
    fun choosingATagShowsOnlyItsPanelsAndAllRestoresThem() {
        // The drop-down keeps the first spelling in panel order: Citra's "nintendo" comes before Dolphin's.
        choose("nintendo")

        assertPanels(dolphin, citra)
        composeRule.onNodeWithText("Tag: nintendo").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_button").assertContentDescriptionEquals("Filtered by nintendo")

        choose("All")

        assertPanels(ppsspp, dolphin, citra)
        composeRule.onNodeWithTag("selected_tag").assertDoesNotExist()
        composeRule.onNodeWithTag("filter_button").assertContentDescriptionEquals("Filter by tag")
    }

    @Test
    fun selectionSurvivesRecreation() {
        choose("PSP")
        assertPanels(ppsspp)

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        assertPanels(ppsspp)
        composeRule.onNodeWithText("Tag: PSP").assertIsDisplayed()
    }

    @Test
    fun deletingTheLastTaggedSourceFallsBackToAll() {
        choose("PSP")

        runBlocking { repository.delete(ppsspp) }
        composeRule.waitForIdle()

        assertPanels(dolphin, citra)
        composeRule.onNodeWithTag("selected_tag").assertDoesNotExist()
    }
}
