package com.emutoolbox.sources

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The export and import snackbar texts, with the app's real (English) resources. */
@RunWith(AndroidJUnit4::class)
class SettingsMessagesTest {
    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

    private fun text(message: SettingsMessage) = settingsMessageText(resources, message)

    @Test
    fun mixedSummaryListsAllThreeCounts() {
        assertEquals("2 sources added, 2 already in the list, 1 invalid", text(SettingsMessage.Imported(2, 2, 1)))
    }

    @Test
    fun zeroAlreadySavedAndInvalidCountsAreLeftOut() {
        assertEquals("3 sources added", text(SettingsMessage.Imported(3, 0, 0)))
        assertEquals("1 source added, 4 invalid", text(SettingsMessage.Imported(1, 0, 4)))
        assertEquals("0 sources added, 3 already in the list", text(SettingsMessage.Imported(0, 3, 0)))
    }

    @Test
    fun addedCountIsAlwaysShown() {
        assertEquals("0 sources added", text(SettingsMessage.Imported(0, 0, 0)))
    }

    @Test
    fun exportAndRejectionMessages() {
        assertEquals("3 sources exported", text(SettingsMessage.Exported(3)))
        assertEquals("1 source exported", text(SettingsMessage.Exported(1)))
        assertEquals("Export failed. The file could not be written.", text(SettingsMessage.ExportFailed))
        assertEquals("Import failed. No sources were added.", text(SettingsMessage.ImportFailed))
        assertEquals("This is not a valid EmuToolBox sources file.", text(SettingsMessage.InvalidFile))
        assertEquals("This file was made by a newer version of EmuToolBox.", text(SettingsMessage.NewerVersion))
        assertEquals("The file is too large. The limit is 1 MiB.", text(SettingsMessage.FileTooLarge))
        assertEquals("The file has too many sources. The limit is 1000.", text(SettingsMessage.TooManySources))
    }
}
