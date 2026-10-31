package com.emutoolbox.sources

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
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

    private fun show(list: List<SourceRow>? = rows) = composeRule.setContent {
        EmuToolBoxTheme {
            SettingsContent(
                sources = list,
                onOpenDrawer = {},
                onAdd = {},
                onEdit = { edited = it },
                onDelete = { id -> rows.removeAll { it.id == id } },
            )
        }
    }

    @Test
    fun showsHeadersAndRows() {
        show()

        composeRule.onNodeWithText("Name").assertIsDisplayed()
        composeRule.onNodeWithText("Source").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertIsDisplayed()
        composeRule.onNodeWithText("PPSSPP").assertIsDisplayed()
        composeRule.onNodeWithText("https://github.com/dolphin-emu/dolphin").assertIsDisplayed()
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
        composeRule.onNodeWithText("No sources yet. Tap Add to watch a GitHub repository.").assertIsDisplayed()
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
