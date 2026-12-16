package com.emutoolbox.sources

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import com.emutoolbox.ui.theme.GameBoy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsHubTest {
    @get:Rule val composeRule = createComposeRule()

    private var drawerTaps = 0
    private var credentialsTaps = 0
    private var sourcesTaps = 0

    private fun show() = composeRule.setContent {
        EmuToolBoxTheme {
            SettingsContent(
                onOpenDrawer = { drawerTaps++ },
                onOpenCredentials = { credentialsTaps++ },
                onOpenSources = { sourcesTaps++ },
            )
        }
    }

    @Test
    fun showsCredentialsAboveSourcesWithNoOverflowMenu() {
        show()

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open navigation menu").assertIsDisplayed().performClick()
        assertEquals(1, drawerTaps)

        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
        composeRule.onNodeWithText("Add").assertDoesNotExist()
        composeRule.onNodeWithText("GitHub account").assertDoesNotExist()
        composeRule.onNodeWithText("RetroAchievements account").assertDoesNotExist()

        val credentialsCard = composeRule.onNodeWithTag("settings_option_credentials")
            .assertIsDisplayed()
            .assertHasClickAction()
        val sourcesCard = composeRule.onNodeWithTag("settings_option_sources")
            .assertIsDisplayed()
            .assertHasClickAction()

        composeRule.onNodeWithText("Credentials").assertIsDisplayed()
        composeRule.onNodeWithText("GitHub and RetroAchievements accounts").assertIsDisplayed()
        composeRule.onNodeWithText("Sources").assertIsDisplayed()
        composeRule.onNodeWithText("Manage watched repositories, import and export").assertIsDisplayed()

        assertTrue(
            "Credentials card is above Sources card",
            credentialsCard.fetchSemanticsNode().boundsInRoot.bottom <=
                sourcesCard.fetchSemanticsNode().boundsInRoot.top,
        )

        credentialsCard.performClick()
        sourcesCard.performClick()
        assertEquals(1, credentialsTaps)
        assertEquals(1, sourcesTaps)
    }

    @Test
    fun optionCardsUseGameBoyFrameGrey() {
        show()

        val bitmap = composeRule.onNodeWithTag("settings_option_credentials").captureToImage().asAndroidBitmap()
        // Sample inside the card padding away from rounded corners and text.
        val sample = Color(bitmap.getPixel(bitmap.width / 2, 4))
        assertEquals("card background is Game Boy frame grey", GameBoy.Frame, sample)
    }
}
