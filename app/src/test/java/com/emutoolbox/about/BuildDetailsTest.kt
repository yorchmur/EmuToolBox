package com.emutoolbox.about

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildDetailsTest {
    private fun line(
        commit: String = "abc1234",
        manufacturer: String = "Google",
        model: String = "Pixel 8a",
    ) = buildDetailsLine(
        versionName = "0.2.4",
        versionCode = 26,
        commit = commit,
        buildType = "release",
        androidRelease = "15",
        sdkInt = 35,
        manufacturer = manufacturer,
        model = model,
    )

    @Test
    fun specExample() {
        assertEquals("EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Google Pixel 8a", line())
    }

    @Test
    fun unknownCommit() {
        assertEquals(
            "EmuToolBox 0.2.4 (26) · unknown · release · Android 15 (API 35) · Google Pixel 8a",
            line(commit = "unknown"),
        )
    }

    @Test
    fun modelThatAlreadyNamesTheManufacturerIsNotRepeated() {
        assertEquals(
            "EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Samsung Galaxy S24",
            line(manufacturer = "samsung", model = "Samsung Galaxy S24"),
        )
    }

    @Test
    fun lowercaseManufacturerIsCapitalised() {
        assertEquals(
            "EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Samsung SM-S921B",
            line(manufacturer = "samsung", model = "SM-S921B"),
        )
    }

    @Test
    fun blankManufacturerLeavesTheModel() {
        assertEquals(
            "EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Pixel 8a",
            line(manufacturer = " ", model = "Pixel 8a"),
        )
    }
}
