package com.emutoolbox.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import com.emutoolbox.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class NavigationTest {
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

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
    fun drawerShowsBothEntriesWithCurrentHighlighted() {
        openDrawer()

        drawerItem("Apps").assertIsDisplayed().assertIsSelected()
        drawerItem("Settings").assertIsDisplayed().assertIsNotSelected()
    }

    @Test
    fun selectingSettingsShowsSettingsAndClosesDrawer() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.waitForIdle()

        assertTopBarTitle("Settings")
        composeRule.onNodeWithText("Add").assertIsDisplayed()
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
    fun addSourceShowsBackArrowInsteadOfDrawer() {
        openDrawer()
        drawerItem("Settings").performClick()
        composeRule.onNodeWithText("Add").performClick()

        composeRule.onNodeWithText("Add a new source").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertTopBarTitle("Settings")
    }
}
