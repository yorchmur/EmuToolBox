package com.emutoolbox.about

import org.junit.Assert.assertEquals
import org.junit.Test

class LicenceEntryTest {
    private fun paragraphs(text: String) = LicenceEntry("id", "name", "licence", text).paragraphs

    @Test
    fun splitsAtBlankLinesAndKeepsLineBreaksInside() {
        val text = "   GNU GENERAL PUBLIC LICENSE\n    Version 3, 29 June 2007\n\n Copyright line\n\n  Preamble\n"
        assertEquals(
            listOf("   GNU GENERAL PUBLIC LICENSE\n    Version 3, 29 June 2007", " Copyright line", "  Preamble"),
            paragraphs(text),
        )
    }

    @Test
    fun windowsLineEndingsAndWhitespaceOnlyLinesSplitToo() {
        assertEquals(listOf("one", "two"), paragraphs("one\r\n  \r\ntwo\r\n"))
    }

    @Test
    fun textWithoutBlankLinesIsOneParagraph() {
        assertEquals(listOf("only\nlines"), paragraphs("only\nlines"))
    }
}
