package com.emutoolbox.sources

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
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
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import com.emutoolbox.MainActivity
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
class AddSourceTest {
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var repository: SourceRepository

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    private fun openAddScreen() {
        composeRule.onNodeWithContentDescription("Open navigation menu").performClick()
        composeRule.onNode(hasText("Settings") and hasAnyAncestor(hasTestTag("drawer"))).performClick()
        composeRule.onNodeWithTag("settings_option_sources").performClick()
        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithText("Add a new source").assertIsDisplayed()
    }

    private val accept get() = composeRule.onNodeWithText("Accept")
    private val nameField get() = composeRule.onNodeWithTag("name_field")
    private val sourceField get() = composeRule.onNodeWithTag("source_field")

    private fun savedNames() = runBlocking { repository.observeSources().first().map { it.name } }

    @Test
    fun opensWithEmptyFieldsAndAcceptDisabled() {
        openAddScreen()

        nameField.assertTextContains("Name")
        sourceField.assertTextContains("Source")
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        accept.assertIsNotEnabled()
    }

    @Test
    fun acceptEnabledOnlyWhenBothFieldsHaveText() {
        openAddScreen()

        nameField.performTextInput("PPSSPP")
        accept.assertIsNotEnabled()

        sourceField.performTextInput("https://github.com/hrydgard/ppsspp")
        accept.assertIsEnabled()
    }

    @Test
    fun whitespaceOnlyNameKeepsAcceptDisabled() {
        openAddScreen()

        nameField.performTextInput("   ")
        sourceField.performTextInput("https://github.com/hrydgard/ppsspp")

        accept.assertIsNotEnabled()
    }

    @Test
    fun invalidUrlShowsErrorAndStaysOpen() {
        openAddScreen()
        nameField.performTextInput("PPSSPP")
        sourceField.performTextInput("http://github.com/hrydgard/ppsspp")

        accept.performClick()

        composeRule.onNodeWithText(
            "Enter an https repository URL on github.com or git.eden-emu.dev, such as https://github.com/owner/repo",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Add a new source").assertIsDisplayed()
        assertTrue(savedNames().isEmpty())
    }

    @Test
    fun duplicateShowsError() {
        runBlocking { repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp") }
        openAddScreen()
        nameField.performTextInput("Again")
        sourceField.performTextInput("https://github.com/HRYDGARD/PPSSPP.git")

        accept.performClick()

        composeRule.onNodeWithText("This repository is already in the list").assertIsDisplayed()
        assertEquals(listOf("PPSSPP"), savedNames())
    }

    @Test
    fun cancelClosesWithoutSaving() {
        openAddScreen()
        nameField.performTextInput("PPSSPP")
        sourceField.performTextInput("https://github.com/hrydgard/ppsspp")

        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Add a new source").assertDoesNotExist()
        composeRule.onNodeWithText("No sources yet. Tap Add to watch a repository.").assertIsDisplayed()
        assertTrue(savedNames().isEmpty())
    }

    @Test
    fun systemBackClosesWithoutSaving() {
        openAddScreen()
        nameField.performTextInput("PPSSPP")
        sourceField.performTextInput("https://github.com/hrydgard/ppsspp")

        Espresso.closeSoftKeyboard()
        Espresso.pressBack()

        composeRule.onNodeWithText("Add a new source").assertDoesNotExist()
        assertTrue(savedNames().isEmpty())
    }

    @Test
    fun successfulAddAppearsLast() {
        runBlocking { repository.add("Dolphin", "https://github.com/dolphin-emu/dolphin") }
        openAddScreen()
        nameField.performTextInput("  PPSSPP ")
        sourceField.performTextInput("https://github.com/hrydgard/ppsspp/")

        accept.performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("Add a new source")).fetchSemanticsNodes().isEmpty()
        }

        val first = composeRule.onNodeWithText("Dolphin").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val added = composeRule.onNodeWithText("PPSSPP").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithText("https://github.com/hrydgard/ppsspp").assertIsDisplayed()
        assertTrue("new row is below the existing one", added.top > first.top)
        assertEquals(listOf("Dolphin", "PPSSPP"), savedNames())
    }

    private val tagsField get() = composeRule.onNodeWithTag("tags_field")

    @Test
    fun tagsFieldIsBelowSourceWithHint() {
        openAddScreen()

        tagsField.assertTextContains("Tags")
        composeRule.onNodeWithText("Separate tags with commas. The tag \"Drivers\" allows ZIP downloads.")
            .assertIsDisplayed()
        val source = sourceField.fetchSemanticsNode().boundsInRoot
        val tags = tagsField.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("tags field is below the source field", tags.top >= source.bottom)
    }

    @Test
    fun addWithTagsShowsThemInSettings() {
        openAddScreen()
        nameField.performTextInput("PPSSPP")
        sourceField.performTextInput("https://github.com/hrydgard/ppsspp")
        tagsField.performTextInput(" Sony , ,PSP,sony ")

        accept.performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("Add a new source")).fetchSemanticsNodes().isEmpty()
        }

        composeRule.onNodeWithText("Sony, PSP").assertIsDisplayed()
        assertEquals(listOf("Sony,PSP"), runBlocking { repository.observeSources().first().map { it.tags } })
    }

    @Test
    fun tooManyTagsShowsErrorAndSavesNothing() {
        openAddScreen()
        nameField.performTextInput("PPSSPP")
        sourceField.performTextInput("https://github.com/hrydgard/ppsspp")
        tagsField.performTextInput((1..21).joinToString(",") { "t$it" })

        accept.performClick()

        composeRule.onNodeWithText("Use at most 20 tags of up to 30 characters each").assertIsDisplayed()
        composeRule.onNodeWithText("Add a new source").assertIsDisplayed()
        assertTrue(savedNames().isEmpty())
    }

    @Test
    fun inputSurvivesRecreation() {
        openAddScreen()
        nameField.performTextInput("PPSSPP")
        sourceField.performTextInput("https://github.com/hrydgard/ppsspp")

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText("Add a new source").assertIsDisplayed()
        nameField.assertTextContains("PPSSPP")
        sourceField.assertTextContains("https://github.com/hrydgard/ppsspp")
        accept.assertIsEnabled()
    }

    private val prereleasesSwitch get() = composeRule.onNodeWithTag("prereleases_switch")

    @Test
    fun prereleasesSwitchIsOffBelowTagsAndAnnouncedAsASwitch() {
        openAddScreen()

        prereleasesSwitch.performScrollTo()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertTextContains("Include pre-releases")
            .assertTextContains("When on, Refresh also considers pre-releases, not only stable releases.")
        val tags = tagsField.fetchSemanticsNode().boundsInRoot
        val switch = prereleasesSwitch.fetchSemanticsNode().boundsInRoot
        assertTrue("switch is below the tags field", switch.top >= tags.bottom)
    }

    @Test
    fun prereleasesSwitchAloneDoesNotEnableAccept() {
        openAddScreen()

        prereleasesSwitch.performScrollTo().performClick().assertIsOn()

        accept.assertIsNotEnabled()
    }

    @Test
    fun addWithPrereleasesOnSavesIt() {
        openAddScreen()
        nameField.performTextInput("BoxShelf")
        sourceField.performTextInput("https://github.com/sassiestrhihno/boxshelf-beta/releases")
        prereleasesSwitch.performScrollTo().performClick()

        accept.performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("Add a new source")).fetchSemanticsNodes().isEmpty()
        }

        val source = runBlocking { repository.observeSources().first().single() }
        assertEquals("https://github.com/sassiestrhihno/boxshelf-beta", source.url)
        assertTrue(source.includePrereleases)
    }

    @Test
    fun prereleasesSwitchSurvivesRecreation() {
        openAddScreen()
        prereleasesSwitch.performScrollTo().performClick()

        composeRule.activityRule.scenario.recreate()

        prereleasesSwitch.performScrollTo().assertIsOn()
    }

    @Test
    fun edenUrlIsAcceptedAndSavedNormalised() {
        openAddScreen()
        nameField.performTextInput("Eden Nightly")
        sourceField.performTextInput("https://git.eden-emu.dev/eden-ci/nightly/releases")

        accept.performClick()

        composeRule.onNodeWithText("Add a new source").assertDoesNotExist()
        val saved = runBlocking { repository.observeSources().first().single() }
        assertEquals("Eden Nightly", saved.name)
        assertEquals("https://git.eden-emu.dev/eden-ci/nightly", saved.url)
        assertEquals("git.eden-emu.dev", saved.host)
    }

    @Test
    fun invalidUrlErrorNamesBothHosts() {
        openAddScreen()
        nameField.performTextInput("GitLab")
        sourceField.performTextInput("https://gitlab.com/a/b")

        accept.performClick()

        composeRule.onNodeWithText(
            "Enter an https repository URL on github.com or git.eden-emu.dev, such as https://github.com/owner/repo",
        ).assertIsDisplayed()
        assertTrue(savedNames().isEmpty())
    }

    @Test
    fun sourceHintNamesBothHosts() {
        openAddScreen()

        // The placeholder shows while the empty field has focus.
        sourceField.performClick()

        sourceField.assertTextContains("https://github.com/owner/repo or https://git.eden-emu.dev/owner/repo")
    }
}
