package com.emutoolbox.about

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LicensesScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private var backs = 0

    private fun show() = composeRule.setContent {
        EmuToolBoxTheme { LicensesScreen(onBack = { backs++ }) }
    }

    private fun waitForList() = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodesWithTag("licence_emutoolbox").fetchSemanticsNodes().isNotEmpty()
    }

    private val okHttpTag = "licence_com.squareup.okhttp3:okhttp"

    private val licenceRow = SemanticsMatcher("is a licence row") { node ->
        val tag = node.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
        tag != null && tag.startsWith("licence_") && !tag.startsWith("licence_text_")
    }

    @Test
    fun emuToolBoxComesFirstWithGpl3() {
        val entries = loadLicenceEntries(InstrumentationRegistry.getInstrumentation().targetContext)
        assertEquals("emutoolbox", entries.first().id)
        assertTrue("third-party libraries follow", entries.size > 1)

        show()
        waitForList()

        composeRule.onNodeWithTag("licence_emutoolbox")
            .assert(hasText("EmuToolBox"))
            .assert(hasText("GNU General Public License v3.0"))
        val appTop = composeRule.onNodeWithTag("licence_emutoolbox").fetchSemanticsNode().boundsInRoot.top
        val rowTops = composeRule.onAllNodes(licenceRow).fetchSemanticsNodes().map { it.boundsInRoot.top }
        assertEquals("EmuToolBox is the top row", rowTops.min(), appTop)
    }

    @Test
    fun okHttpIsListedUnderApache2() {
        show()
        waitForList()

        composeRule.onNodeWithTag("licences_list").performScrollToNode(hasTestTag(okHttpTag))
        val row = composeRule.onNodeWithTag(okHttpTag)
        row.assert(hasText("okhttp", substring = true, ignoreCase = true))
        row.assert(hasText("Apache License 2.0"))
    }

    @Test
    fun tappingEmuToolBoxShowsTheGplText() {
        show()
        waitForList()

        composeRule.onNodeWithTag("licence_emutoolbox").performClick()

        composeRule.onNodeWithTag("licence_text_emutoolbox", useUnmergedTree = true)
            .assert(hasText("GNU GENERAL PUBLIC LICENSE", substring = true))
            .assert(hasText("Version 3, 29 June 2007", substring = true))
    }

    @Test
    fun tappingALibraryShowsItsLicenceText() {
        show()
        waitForList()

        composeRule.onNodeWithTag("licences_list").performScrollToNode(hasTestTag(okHttpTag))
        composeRule.onNodeWithTag(okHttpTag).performClick()

        composeRule.onNodeWithTag("licence_text_com.squareup.okhttp3:okhttp", useUnmergedTree = true)
            .assert(hasText("Apache License", substring = true))
    }

    @Test
    fun backArrowCallsBack() {
        show()

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
    }

    @Test
    fun expandedRowSurvivesStateRestoration() {
        val entries = listOf(
            LicenceEntry("emutoolbox", "EmuToolBox", "GNU General Public License v3.0", "GPL TEXT"),
            LicenceEntry("lib", "lib", "Apache License 2.0", "APACHE TEXT"),
        )
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { EmuToolBoxTheme { LicensesContent(entries = entries, onBack = {}) } }

        composeRule.onNodeWithTag("licence_emutoolbox").performClick()
        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag("licence_text_emutoolbox", useUnmergedTree = true).assertIsDisplayed()
    }
}
