package com.emutoolbox.sources

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val rows = mutableStateListOf(
        SourceRow(1, "PPSSPP", "https://github.com/hrydgard/ppsspp", listOf("Sony", "PSP")),
        SourceRow(2, "Dolphin", "https://github.com/dolphin-emu/dolphin"),
    )

    private var edited: Long? = null
    private var backTaps = 0
    private var exports = 0
    private var imports = 0

    private fun show(list: List<SourceRow>? = rows) = composeRule.setContent {
        EmuToolBoxTheme {
            SourcesSettingsContent(
                sources = list,
                onBack = { backTaps++ },
                onAdd = {},
                onEdit = { edited = it },
                onDelete = { id -> rows.removeAll { it.id == id } },
                onExport = { exports++ },
                onImport = { imports++ },
            )
        }
    }

    private fun openMenu() = composeRule.onNodeWithContentDescription("More options").assertHasClickAction().performClick()

    /** A real touch through the window manager, so the menu's popup sees it as a tap outside. */
    private fun tapOnScreen(node: SemanticsNode) {
        val center = node.positionOnScreen + Offset(node.size.width / 2f, node.size.height / 2f)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val time = SystemClock.uptimeMillis()
        instrumentation.sendPointerSync(MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, center.x, center.y, 0))
        instrumentation.sendPointerSync(MotionEvent.obtain(time, time + 50, MotionEvent.ACTION_UP, center.x, center.y, 0))
        composeRule.waitForIdle()
    }

    @Test
    fun overflowMenuShowsExportAndImport() {
        show()

        openMenu()

        composeRule.onNodeWithText("Export sources").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Import sources").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Add").assertIsDisplayed()
        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
    }

    @Test
    fun exportIsDisabledWithNoSources() {
        show(emptyList())

        openMenu()

        composeRule.onNodeWithText("Export sources").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithText("Import sources").assertIsEnabled()
    }

    @Test
    fun tappingOutsideClosesTheMenu() {
        show()
        openMenu()
        composeRule.onNodeWithText("Export sources").assertIsDisplayed()

        tapOnScreen(composeRule.onNodeWithText("Name").fetchSemanticsNode())

        composeRule.onNodeWithText("Export sources").assertDoesNotExist()
        composeRule.onNodeWithText("Import sources").assertDoesNotExist()
        assertEquals(0, exports + imports)
        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
    }

    @Test
    fun backClosesTheMenu() {
        show()
        openMenu()
        composeRule.onNodeWithText("Import sources").assertIsDisplayed()

        Espresso.pressBack()

        composeRule.onNodeWithText("Import sources").assertDoesNotExist()
        assertEquals(0, exports + imports)
    }

    @Test
    fun choosingAnItemCallsItsCallbackAndClosesTheMenu() {
        show()

        openMenu()
        composeRule.onNodeWithText("Export sources").performClick()
        assertEquals(1, exports)
        composeRule.onNodeWithText("Export sources").assertDoesNotExist()

        openMenu()
        composeRule.onNodeWithText("Import sources").performClick()
        assertEquals(1, imports)
        assertEquals(1, exports)
        composeRule.onNodeWithText("Import sources").assertDoesNotExist()
    }

    @Test
    fun showsHeadersAndRows() {
        show()

        composeRule.onNodeWithText("Sources").assertIsDisplayed()
        composeRule.onNodeWithText("Name").assertIsDisplayed()
        composeRule.onNodeWithText("Source").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsDisplayed()
        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
        composeRule.onNodeWithText("https://github.com/dolphin-emu/dolphin").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backTaps)
    }

    @Test
    fun confirmingDeleteRemovesTheRow() {
        show()

        composeRule.onNodeWithContentDescription("Delete PPSSPP").performClick()
        composeRule.onNodeWithText("PPSSPP will be removed together with its release information.").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.onNodeWithText("PPSSPP").assertDoesNotExist()
        composeRule.onNodeWithText("Dolphin").assertIsDisplayed()
    }

    @Test
    fun dismissingDeleteKeepsTheRow() {
        show()

        composeRule.onNodeWithContentDescription("Delete PPSSPP").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Delete source?").assertDoesNotExist()
        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
    }

    @Test
    fun editButtonComesBeforeDeleteAndOpensThatSource() {
        show()

        val edit = composeRule.onNodeWithContentDescription("Edit PPSSPP").assertIsDisplayed().assertHasClickAction()
        val delete = composeRule.onNodeWithContentDescription("Delete PPSSPP").assertIsDisplayed()
        assertTrue(
            "edit is left of delete",
            edit.fetchSemanticsNode().boundsInRoot.right <= delete.fetchSemanticsNode().boundsInRoot.left,
        )

        edit.performClick()

        assertEquals(1L, edited)
        composeRule.onNodeWithText("Delete source?").assertDoesNotExist()
    }

    @Test
    fun emptyListShowsMessage() {
        show(emptyList())

        composeRule.onNodeWithText("Name").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsDisplayed()
        composeRule.onNodeWithText("No sources yet. Tap Add to watch a repository.").assertIsDisplayed()
    }

    @Test
    fun tagsAreShownUnderTheName() {
        show()

        val name = composeRule.onNodeWithText("PPSSPP").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val tags = composeRule.onNodeWithText("Sony, PSP").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val source = composeRule.onNodeWithText("https://github.com/hrydgard/ppsspp").fetchSemanticsNode().boundsInRoot
        assertTrue("tags line is below the name", tags.top >= name.bottom)
        assertEquals("tags line starts with the name", name.left, tags.left, 1f)
        assertTrue("tags line stays in the Name column", tags.right <= source.left)
    }

    @Test
    fun rowWithoutTagsHasNoTagsLine() {
        show(listOf(SourceRow(2, "Dolphin", "https://github.com/dolphin-emu/dolphin")))

        composeRule.onNodeWithText("Dolphin").assertIsDisplayed()
        composeRule.onAllNodesWithTag("source_tags").assertCountEquals(0)
    }

    @Test
    fun longTagListStaysOnOneLine() {
        val tags = (1..12).map { "Handheld$it" }
        show(listOf(SourceRow(3, "Long", "https://github.com/a/b", tags)))

        val node = composeRule.onNodeWithText(tags.joinToString(", ")).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.single()

        assertEquals(1, layout.lineCount)
        assertTrue("Expected an ellipsis", layout.isLineEllipsized(0))
    }

    @Test
    fun longValuesStayOnOneLine() {
        val longUrl = "https://github.com/a-very-long-organisation-name/an-even-longer-repository-name-for-testing"
        rows.add(SourceRow(3, "Long", longUrl))
        show()

        val node = composeRule.onNodeWithText(longUrl).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.single()

        assertEquals(1, layout.lineCount)
        assertTrue("Expected an ellipsis", layout.isLineEllipsized(0))
    }
}
