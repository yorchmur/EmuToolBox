package com.emutoolbox.shell

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotDisplayed

/** The modal drawer stays composed while closed; it only has to be off screen. */
fun SemanticsNodeInteraction.assertDoesNotExistOrIsHidden() {
    try {
        fetchSemanticsNode()
    } catch (_: AssertionError) {
        return
    }
    assertIsNotDisplayed()
}
