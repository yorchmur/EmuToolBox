package com.emutoolbox.updates

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.emutoolbox.MainActivity
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.sources.AddSourceResult
import com.emutoolbox.sources.SourceRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

/** The updates filter against the real view model and an in-memory database. */
@HiltAndroidTest
class AppsUpdatesFilterTest {
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var repository: SourceRepository

    @Inject lateinit var refresh: RefreshUseCase

    @Inject lateinit var panelDao: PanelDao

    private var ppsspp = 0L
    private var dolphin = 0L

    @Before
    fun setUp() {
        hiltRule.inject()
        runBlocking {
            ppsspp = (repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "") as AddSourceResult.Added).id
            dolphin = (repository.add("Dolphin", "https://github.com/dolphin-emu/dolphin", "") as AddSourceResult.Added).id
            refresh()
            // Both get v1 with nothing downloaded; downloading Dolphin's leaves only PPSSPP with an update.
            panelDao.setPendingDownload(dolphin, 1, "v1")
            panelDao.completePendingDownload(dolphin, 1)
        }
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag("panel_$dolphin")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun assertPanels(vararg shown: Long) {
        listOf(ppsspp, dolphin).forEach { id ->
            val node = composeRule.onNodeWithTag("panel_$id")
            if (id in shown) node.assertExists() else node.assertDoesNotExist()
        }
    }

    @Test
    fun filterSurvivesRecreation() {
        composeRule.onNodeWithTag("update_counter").assertIsOff().performClick()
        composeRule.waitForIdle()
        assertPanels(ppsspp)

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        assertPanels(ppsspp)
        composeRule.onNodeWithTag("update_counter").assertIsOn()
    }
}
