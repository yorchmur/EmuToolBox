package com.emutoolbox.shell

import android.content.ClipboardManager
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.emutoolbox.BuildConfig
import com.emutoolbox.MainActivity
import com.emutoolbox.data.account.RetroAchievementsCredentialStore
import com.emutoolbox.data.account.StoredCredentials
import com.emutoolbox.data.account.StoredRetroAchievementsCredentials
import com.emutoolbox.data.account.TokenStore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class NavigationTest {
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var tokenStore: TokenStore
    @Inject lateinit var raCredentialStore: RetroAchievementsCredentialStore

    @Before
    fun inject() = hiltRule.inject()

    private fun drawerItem(label: String) = composeRule.onNode(hasText(label) and hasAnyAncestor(hasTestTag("drawer")))

    private fun assertTopBarTitle(title: String) =
        composeRule.onNode(hasText(title) and !hasAnyAncestor(hasTestTag("drawer"))).assertIsDisplayed()

    private fun openDrawer() = composeRule.onNodeWithContentDescription("Open navigation menu").performClick()

    @Test
    fun startsOnApps() {
        assertTopBarTitle("Apps")
        composeRule.onNodeWithText("Refresh").assertIsDisplayed()
    }

    @Test
    fun drawerShowsFourEntriesInOrderWithCurrentHighlighted() {
        openDrawer()

        drawerItem("Apps").assertIsDisplayed().assertIsSelected()
        drawerItem("RetroAchievements").assertIsDisplayed().assertIsNotSelected()
        drawerItem("Settings").assertIsDisplayed().assertIsNotSelected()
        drawerItem("About").assertIsDisplayed().assertIsNotSelected()
        val tops = listOf("Apps", "RetroAchievements", "Settings", "About")
            .map { drawerItem(it).fetchSemanticsNode().boundsInRoot.top }
        assertEquals("drawer order Apps, RetroAchievements, Settings, About", tops.sorted(), tops)
    }

    @Test
    fun selectingRetroAchievementsShowsScreenAndBackReturnsToApps() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")

        openDrawer()
        drawerItem("RetroAchievements").performClick()
        composeRule.waitForIdle()

        assertTopBarTitle("RetroAchievements")
        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()

        openDrawer()
        drawerItem("RetroAchievements").assertIsSelected()
        Espresso.pressBack()
        composeRule.waitForIdle()

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Apps")
    }

    @Test
    fun retroAchievementsSubScreensDisableDrawerAndTrackingSurvivesRecreation() {
        raCredentialStore.save(StoredRetroAchievementsCredentials("RetroPlayer", "ra_test_key"))

        openDrawer()
        drawerItem("RetroAchievements").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ra_platform_selector").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("ra_platform_selector").performClick()
        composeRule.onNodeWithText("SNES").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ra_game_355").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("ra_game_355").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ra_achievement_1001").fetchSemanticsNodes().isNotEmpty()
        }

        // Drawer swipe must stay disabled on Game Details.
        composeRule.onNodeWithTag("ra_achievements_list").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()

        // Expand achievement and enter full-screen tracking mode.
        composeRule.onNodeWithTag("ra_achievement_1001").performClick()
        composeRule.onNodeWithTag("ra_track_1001").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ra_tracking_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // Drawer swipe must stay disabled on Tracking mode.
        composeRule.onNodeWithTag("ra_tracking_screen").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()

        // Activity recreation preserves tracking mode with title, description, and comments.
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ra_tracking_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Master Sword").assertIsDisplayed()
        composeRule.onNodeWithText("Pull the Master Sword from the pedestal in the Lost Woods.").assertIsDisplayed()
        composeRule.onNodeWithText("Collect all three pendants first.").assertIsDisplayed()

        // Back exits Tracking -> Game Details -> RetroAchievements.
        composeRule.onNodeWithTag("ra_tracking_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ra_achievements_list").assertExists()
    }

    @Test
    fun selectingSettingsShowsSettingsAndClosesDrawer() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()

        assertTopBarTitle("Settings")
        composeRule.onNodeWithTag("settings_option_credentials").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_option_sources").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()

        openDrawer()
        drawerItem("Settings").assertIsSelected()
    }

    @Test
    fun backFromSettingsReturnsToApps() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")

        Espresso.pressBack()

        assertTopBarTitle("Apps")
    }

    @Test
    fun settingsSubScreensNavigateAndReturnToSettings() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_option_credentials").performClick()
        composeRule.waitForIdle()
        assertTopBarTitle("Credentials")
        composeRule.onNodeWithTag("github_account").assertIsDisplayed()
        composeRule.onNodeWithTag("retroachievements_account").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")

        composeRule.onNodeWithTag("settings_option_sources").performClick()
        composeRule.waitForIdle()
        assertTopBarTitle("Sources")
        composeRule.onNodeWithText("Add").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed()

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Apps")
    }

    @Test
    fun drawerDoesNotOpenBySwipeOnSettingsSubScreens() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_option_credentials").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_credentials_content").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()
        assertTopBarTitle("Credentials")

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_option_sources").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_sources_content").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()
        assertTopBarTitle("Sources")
    }

    @Test
    fun settingsSubScreensSurviveRecreation() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_option_credentials").performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        assertTopBarTitle("Credentials")
        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")

        composeRule.onNodeWithTag("settings_option_sources").performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        assertTopBarTitle("Sources")
        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")
    }

    @Test
    fun openSettingsFromEmptyAppsJumpsToSourcesWithSettingsOnBackStack() {
        composeRule.onNodeWithText("Open Settings").performClick()
        composeRule.waitForIdle()

        assertTopBarTitle("Sources")
        composeRule.onNodeWithText("Add").assertIsDisplayed()

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Apps")
    }

    @Test
    fun openSettingsFromSignedOutRetroAchievementsJumpsToCredentialsWithSettingsOnBackStack() {
        openDrawer()
        drawerItem("RetroAchievements").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Open Settings").performClick()
        composeRule.waitForIdle()

        assertTopBarTitle("Credentials")
        composeRule.onNodeWithTag("retroachievements_account").assertIsDisplayed()

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Settings")

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("Apps")
    }

    @Test
    fun addSourceShowsBackArrowInsteadOfDrawer() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.onNodeWithTag("settings_option_sources").performClick()
        composeRule.onNodeWithText("Add").performClick()

        composeRule.onNodeWithText("Add a new source").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertTopBarTitle("Sources")
    }

    private fun openAbout() {
        openDrawer()
        drawerItem("About").performClick()
        composeRule.waitForIdle()
    }

    private fun openLicences() {
        openAbout()
        composeRule.onNodeWithText("Open-source licences").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("licence_emutoolbox").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun selectingAboutShowsAboutAndClosesDrawer() {
        openAbout()

        assertTopBarTitle("About")
        composeRule.onNodeWithTag("about_content").assertExists()
        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()

        openDrawer()
        drawerItem("About").assertIsSelected()
        drawerItem("Apps").assertIsNotSelected()
    }

    @Test
    fun backFromAboutOpenedFromSettingsReturnsToApps() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()
        openAbout()
        assertTopBarTitle("About")

        Espresso.pressBack()

        assertTopBarTitle("Apps")
    }

    @Test
    fun backFromLicencesReturnsToAbout() {
        openLicences()
        assertTopBarTitle("Open-source licences")

        Espresso.pressBack()
        composeRule.waitForIdle()

        assertTopBarTitle("About")
    }

    @Test
    fun licencesBackArrowReturnsToAbout() {
        openLicences()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        assertTopBarTitle("About")
    }

    @Test
    fun drawerDoesNotOpenBySwipeOnLicences() {
        openLicences()

        composeRule.onNodeWithTag("licences_list").performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        composeRule.onNode(hasTestTag("drawer")).assertDoesNotExistOrIsHidden()
        assertTopBarTitle("Open-source licences")
    }

    @Test
    fun drawerOpensBySwipeOnAbout() {
        openAbout()

        composeRule.onNodeWithTag("about_content").performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        drawerItem("About").assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun aboutSurvivesRecreation() {
        openAbout()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        assertTopBarTitle("About")
        listOf(
            "Version ${BuildConfig.VERSION_NAME}",
            "Last updated in ${BuildConfig.LAST_UPDATE_YEAR}",
            "Version code: ${BuildConfig.VERSION_CODE}",
            "Commit: ${BuildConfig.GIT_COMMIT}",
            "Build type: ${BuildConfig.BUILD_TYPE}",
            "• Kotlin",
            "• Kotlin Coroutines",
        ).forEach { composeRule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
    }

    @Test
    fun licencesSurviveRecreationWithExpandedRow() {
        openLicences()
        composeRule.onNodeWithTag("licence_emutoolbox").performClick()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("licence_emutoolbox").fetchSemanticsNodes().isNotEmpty()
        }

        assertTopBarTitle("Open-source licences")
        composeRule.onNodeWithTag("licence_text_emutoolbox", useUnmergedTree = true).assertExists()
        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("About")
    }

    @Test
    fun aboutShowsNoAccountDataWhenSignedIn() {
        val token = "gho_testSecretToken1234567890"
        val login = "octocat-test-login"
        val raUser = "ra-test-player"
        val raKey = "ra_secretWebApiKey987654321"
        tokenStore.save(StoredCredentials(token = token, login = login))
        raCredentialStore.save(StoredRetroAchievementsCredentials(username = raUser, apiKey = raKey))

        openLicences()
        val forbidden = listOfNotNull(
            token,
            login,
            raUser,
            raKey,
            BuildConfig.GITHUB_CLIENT_ID.takeIf { it.isNotBlank() },
        )
        forbidden.forEach { composeRule.onAllNodes(hasText(it, substring = true)).assertCountEquals(0) }

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTopBarTitle("About")
        forbidden.forEach { composeRule.onAllNodes(hasText(it, substring = true)).assertCountEquals(0) }

        composeRule.onNodeWithText("Copy").performScrollTo().performClick()
        composeRule.waitForIdle()
        val copied = clipboardText()
        assertTrue("build details were copied: $copied", copied?.startsWith("EmuToolBox ") == true)
        forbidden.forEach { assertFalse("copied text leaks $it", copied.orEmpty().contains(it)) }
    }

    private fun clipboardText(): String? {
        var text: String? = null
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val clipboard = instrumentation.targetContext.getSystemService(ClipboardManager::class.java)
            text = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        }
        return text
    }
}
