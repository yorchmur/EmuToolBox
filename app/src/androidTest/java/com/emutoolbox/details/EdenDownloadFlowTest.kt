package com.emutoolbox.details

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.emutoolbox.MainActivity
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.sources.AddSourceResult
import com.emutoolbox.sources.SourceRepository
import com.emutoolbox.testing.FakeDownloads
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

/** Details for an Eden source, from the Apps panel to a download handed to the (fake) `Downloader`. */
@HiltAndroidTest
class EdenDownloadFlowTest {
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var repository: SourceRepository

    @Inject lateinit var panelDao: PanelDao

    private val apkNames = listOf("chromeos", "legacy", "optimized", "standard").map { "Eden-Android-v0.2.1-$it.apk" }

    private var sourceId = 0L

    @Before
    fun setUp() {
        hiltRule.inject()
        FakeDownloads.enqueued.clear()
        runBlocking {
            sourceId = (repository.add("Eden", "https://git.eden-emu.dev/eden-emu/eden") as AddSourceResult.Added).id
            panelDao.createMissingPanels()
            panelDao.recordSuccess(
                sourceId = sourceId,
                repoKey = "git.eden-emu.dev/eden-emu/eden",
                tag = "v0.2.1",
                releaseUrl = "https://git.eden-emu.dev/eden-emu/eden/releases/tag/v0.2.1",
                checkedAt = 1,
                assets = apkNames.map {
                    ReleaseAssetEntity(sourceId = sourceId, name = it, downloadUrl = "https://stable.eden-emu.dev/v0.2.1/$it")
                },
            )
        }
    }

    private fun openDetails() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("Details") and hasAnyAncestor(hasTestTag("panel_$sourceId")))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText("Details") and hasAnyAncestor(hasTestTag("panel_$sourceId"))).performClick()
        composeRule.onNodeWithText("Details of Eden").assertIsDisplayed()
    }

    @Test
    fun downloadListsTheFourApksAndStartsTheChosenOne() {
        openDetails()

        composeRule.onNodeWithText("Download").performClick()

        composeRule.onNodeWithText("Choose a file to download").assertIsDisplayed()
        apkNames.forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        assertTrue("opening the list starts nothing", FakeDownloads.enqueued.isEmpty())

        composeRule.onNodeWithText("Eden-Android-v0.2.1-standard.apk").performClick()

        composeRule.waitUntil(5_000) { FakeDownloads.enqueued.isNotEmpty() }
        assertEquals(
            listOf("https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-standard.apk" to "Eden-Android-v0.2.1-standard.apk"),
            FakeDownloads.enqueued.toList(),
        )
        composeRule.onNodeWithText(
            "Download started: Eden-Android-v0.2.1-standard.apk. Progress is shown in the notification.",
        ).assertIsDisplayed()
    }
}
