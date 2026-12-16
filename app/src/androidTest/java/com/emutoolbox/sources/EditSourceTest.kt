package com.emutoolbox.sources

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import com.emutoolbox.MainActivity
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.updates.RefreshUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class EditSourceTest {
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var repository: SourceRepository

    @Inject lateinit var panelDao: PanelDao

    @Inject lateinit var refresh: RefreshUseCase

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    private fun add(name: String, url: String): Long =
        runBlocking { (repository.add(name, url) as AddSourceResult.Added).id }

    private fun saved(): List<SourceEntity> = runBlocking { repository.observeSources().first() }

    private fun goTo(screen: String) {
        composeRule.onNodeWithContentDescription("Open navigation menu").performClick()
        composeRule.onNode(hasText(screen) and hasAnyAncestor(hasTestTag("drawer"))).performClick()
        composeRule.waitForIdle()
    }

    private fun openSources() {
        if (composeRule.onAllNodes(hasTestTag("settings_sources_content")).fetchSemanticsNodes().isNotEmpty()) return
        goTo("Settings")
        composeRule.onNodeWithTag("settings_option_sources").performClick()
        composeRule.waitForIdle()
    }

    private fun openEdit(name: String) {
        openSources()
        composeRule.onNodeWithContentDescription("Edit $name").performClick()
        composeRule.onNodeWithText("Edit source").assertIsDisplayed()
    }

    private fun returnToAppsFromSources() {
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        goTo("Apps")
    }

    private fun waitUntilClosed() = composeRule.waitUntil(5_000) {
        composeRule.onAllNodes(hasText("Edit source")).fetchSemanticsNodes().isEmpty()
    }

    private val accept get() = composeRule.onNodeWithText("Accept")
    private val nameField get() = composeRule.onNodeWithTag("name_field")
    private val sourceField get() = composeRule.onNodeWithTag("source_field")

    private fun top(node: SemanticsNodeInteraction) = node.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top

    @Test
    fun editOpensPrefilledForm() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")

        openEdit("PPSSPP")

        nameField.assertTextContains("PPSSPP")
        sourceField.assertTextContains("https://github.com/hrydgard/ppsspp")
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        accept.assertIsEnabled()
    }

    private val tagsField get() = composeRule.onNodeWithTag("tags_field")

    @Test
    fun editOpensWithSavedTags() {
        runBlocking { repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony,PSP") }

        openEdit("PPSSPP")

        tagsField.assertTextContains("Sony, PSP")
        composeRule.onNodeWithText("Separate tags with commas. The tag \"Drivers\" allows ZIP downloads.")
            .assertIsDisplayed()
    }

    @Test
    fun clearingTagsRemovesTheTagsLine() {
        runBlocking { repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony,PSP") }
        openEdit("PPSSPP")

        tagsField.performTextClearance()
        accept.performClick()
        waitUntilClosed()

        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
        composeRule.onNodeWithText("Sony, PSP").assertDoesNotExist()
        assertEquals(listOf(""), saved().map { it.tags })
    }

    @Test
    fun tagLimitErrorWhileEditing() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")

        tagsField.performTextReplacement("a".repeat(31))
        accept.performClick()

        composeRule.onNodeWithText("Use at most 20 tags of up to 30 characters each").assertIsDisplayed()
        composeRule.onNodeWithText("Edit source").assertIsDisplayed()
        assertEquals(listOf(""), saved().map { it.tags })
    }

    @Test
    fun blankNameDisablesAccept() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")

        nameField.performTextClearance()

        accept.assertIsNotEnabled()
    }

    @Test
    fun editedRowKeepsItsPosition() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        add("Dolphin", "https://github.com/dolphin-emu/dolphin")
        add("Azahar", "https://github.com/azahar-emu/azahar")
        openEdit("Dolphin")

        sourceField.performTextReplacement("https://github.com/dolphin-emu/dolphin-mmj")
        accept.performClick()
        waitUntilClosed()

        val first = top(composeRule.onNodeWithText("Azahar"))
        val edited = top(composeRule.onNodeWithText("Dolphin"))
        val last = top(composeRule.onNodeWithText("PPSSPP"))
        assertTrue("edited row stays second", first < edited && edited < last)
        assertEquals(listOf("Azahar", "Dolphin", "PPSSPP"), saved().map { it.name })
    }

    @Test
    fun renamedRowMoves() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        add("Dolphin", "https://github.com/dolphin-emu/dolphin")
        add("Azahar", "https://github.com/azahar-emu/azahar")
        openEdit("Azahar")

        nameField.performTextReplacement("RetroArch")
        accept.performClick()
        waitUntilClosed()

        val first = top(composeRule.onNodeWithText("Dolphin"))
        val middle = top(composeRule.onNodeWithText("PPSSPP"))
        val renamed = top(composeRule.onNodeWithText("RetroArch"))
        assertTrue("renamed row moves to the end", first < middle && middle < renamed)
        assertEquals(listOf("Dolphin", "PPSSPP", "RetroArch"), saved().map { it.name })
    }

    @Test
    fun cancelKeepsTheSource() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")
        nameField.performTextReplacement("Changed")
        sourceField.performTextReplacement("https://github.com/a/b")

        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Edit source").assertDoesNotExist()
        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
        assertEquals(listOf("PPSSPP" to "hrydgard/ppsspp"), saved().map { it.name to it.repoKey })
    }

    @Test
    fun systemBackKeepsTheSource() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")
        nameField.performTextReplacement("Changed")

        Espresso.closeSoftKeyboard()
        Espresso.pressBack()

        composeRule.onNodeWithText("Edit source").assertDoesNotExist()
        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
        assertEquals(listOf("PPSSPP"), saved().map { it.name })
    }

    @Test
    fun invalidUrlShowsErrorAndStaysOpen() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")
        sourceField.performTextReplacement("https://gitlab.com/a/b")

        accept.performClick()

        composeRule.onNodeWithText(
            "Enter an https repository URL on github.com or git.eden-emu.dev, such as https://github.com/owner/repo",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Edit source").assertIsDisplayed()
        assertEquals(listOf("hrydgard/ppsspp"), saved().map { it.repoKey })
    }

    @Test
    fun duplicateOfAnotherSourceShowsError() {
        add("RetroArch", "https://github.com/libretro/RetroArch")
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")
        sourceField.performTextReplacement("https://github.com/LIBRETRO/retroarch")

        accept.performClick()

        composeRule.onNodeWithText("This repository is already in the list").assertIsDisplayed()
        assertEquals(listOf("hrydgard/ppsspp", "libretro/retroarch"), saved().map { it.repoKey })
    }

    private val prereleasesSwitch get() = composeRule.onNodeWithTag("prereleases_switch")

    @Test
    fun editOpensWithSavedPrereleaseSetting() {
        runBlocking { repository.add("Beta", "https://github.com/a/beta", includePrereleases = true) }
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")

        openEdit("Beta")
        prereleasesSwitch.performScrollTo().assertIsOn()
        Espresso.pressBack()
        waitUntilClosed()

        openEdit("PPSSPP")
        prereleasesSwitch.performScrollTo().assertIsOff()
    }

    @Test
    fun turningPrereleasesOnSavesIt() {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")

        prereleasesSwitch.performScrollTo().performClick()
        accept.performClick()
        waitUntilClosed()

        assertTrue(saved().single { it.id == id }.includePrereleases)
    }

    @Test
    fun changedPrereleaseSettingSurvivesRecreation() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")
        prereleasesSwitch.performScrollTo().performClick()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText("Edit source").assertIsDisplayed()
        prereleasesSwitch.performScrollTo().assertIsOn()
    }

    @Test
    fun editedInputSurvivesRecreation() {
        add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        openEdit("PPSSPP")
        nameField.performTextReplacement("PPSSPP Gold")

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText("Edit source").assertIsDisplayed()
        nameField.assertTextContains("PPSSPP Gold")
        sourceField.assertTextContains("https://github.com/hrydgard/ppsspp")
    }

    /** Refreshes (the fake checker reports v1) and records v0 as the downloaded version. */
    private fun checkWithUpdate(id: Long) = runBlocking {
        refresh()
        panelDao.setPendingDownload(id, downloadId = 7, tag = "v0")
        panelDao.completePendingDownload(id, downloadId = 7)
    }

    private fun panelText(id: Long, text: String) =
        composeRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("panel_$id")), useUnmergedTree = true)

    private val counter get() = composeRule.onNodeWithTag("update_counter")

    @Test
    fun repositoryChangeShowsNotCheckedPanel() {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        checkWithUpdate(id)
        counter.assertContentDescriptionEquals("1 update available")

        openEdit("PPSSPP")
        sourceField.performTextReplacement("https://github.com/hrydgard/ppsspp-next")
        accept.performClick()
        waitUntilClosed()
        returnToAppsFromSources()

        panelText(id, "Not checked yet").assertExists()
        panelText(id, "Update available").assertDoesNotExist()
        counter.assertContentDescriptionEquals("0 updates available")

        composeRule.onNode(hasText("Details") and hasAnyAncestor(hasTestTag("panel_$id"))).performClick()
        composeRule.onNodeWithTag("previous_version").assertTextContains("None")
        composeRule.onNodeWithTag("new_version").assertTextContains("Unknown")
    }

    @Test
    fun renameShowsNewNameAndKeepsVersions() {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        checkWithUpdate(id)

        openEdit("PPSSPP")
        nameField.performTextReplacement("PPSSPP Gold")
        accept.performClick()
        waitUntilClosed()
        returnToAppsFromSources()

        panelText(id, "PPSSPP Gold").assertExists()
        panelText(id, "Update available").assertExists()
        counter.assertContentDescriptionEquals("1 update available")

        composeRule.onNode(hasText("Details") and hasAnyAncestor(hasTestTag("panel_$id"))).performClick()
        composeRule.onNodeWithText("Details of PPSSPP Gold").assertIsDisplayed()
        composeRule.onNodeWithTag("previous_version").assertTextContains("v0")
        composeRule.onNodeWithTag("new_version").assertTextContains("v1")
    }
}
