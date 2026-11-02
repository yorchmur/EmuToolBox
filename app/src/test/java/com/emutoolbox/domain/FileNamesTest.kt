package com.emutoolbox.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FileNamesTest {

    @Test
    fun `path traversal is stripped to the last segment`() {
        assertEquals("evil.apk", sanitizeFileName("../../evil.apk", ".apk"))
        assertEquals("evil.apk", sanitizeFileName("..\\..\\evil.apk", ".apk"))
        assertEquals("evil.apk", sanitizeFileName("/sdcard/Download/evil.apk", ".apk"))
    }

    @Test
    fun `unsafe characters are replaced`() {
        assertEquals("My_App_v1.0__arm_.apk", sanitizeFileName("My App v1.0 (arm).apk", ".apk"))
        assertEquals("a_b_c.apk", sanitizeFileName("a:b*c.apk", ".apk"))
        assertEquals("_.apk", sanitizeFileName("\u0000.apk", ".apk"))
    }

    @Test
    fun `leading dots are removed`() {
        assertEquals("hidden.apk", sanitizeFileName(".hidden.apk", ".apk"))
        assertEquals("hidden.apk", sanitizeFileName("...hidden.apk", ".apk"))
    }

    @Test
    fun `apk extension is enforced`() {
        assertEquals("app.apk", sanitizeFileName("app", ".apk"))
        assertEquals("app.apk", sanitizeFileName("app.APK", ".apk"))
        assertEquals("app.zip.apk", sanitizeFileName("app.zip", ".apk"))
        assertEquals("apk.apk", sanitizeFileName(".apk", ".apk"))
    }

    @Test
    fun `empty names fall back to a default`() {
        assertEquals("download.apk", sanitizeFileName("", ".apk"))
        assertEquals("download.apk", sanitizeFileName("../", ".apk"))
        assertEquals("download.apk", sanitizeFileName("...", ".apk"))
    }

    @Test
    fun `safe names are unchanged`() {
        assertEquals("PPSSPP-v1.19-arm64-v8a.apk", sanitizeFileName("PPSSPP-v1.19-arm64-v8a.apk", ".apk"))
    }

    @Test
    fun `existing name gets a numbered suffix`() = runTest {
        val existing = setOf("app.apk", "app (1).apk")
        assertEquals("other.apk", uniqueFileName("other.apk") { it in existing })
        assertEquals("app (2).apk", uniqueFileName("app.apk") { it in existing })
        assertEquals("solo (1).apk", uniqueFileName("solo.apk") { it == "solo.apk" })
    }

    @Test
    fun `unsafe ZIP name keeps the zip extension`() {
        assertEquals("turnip_v24.zip", sanitizeFileName("../drivers/turnip v24.zip", ".zip"))
        assertEquals("Driver.zip", sanitizeFileName("Driver.ZIP", ".zip"))
        assertEquals("download.zip", sanitizeFileName("../", ".zip"))
    }

    @Test
    fun `extension follows the asset type`() {
        assertEquals(".zip", downloadExtension("turnip.ZIP"))
        assertEquals(".apk", downloadExtension("app.apk"))
    }

    @Test
    fun `existing ZIP gets a numbered suffix before zip`() = runTest {
        assertEquals("turnip-v24 (1).zip", uniqueFileName("turnip-v24.zip") { it == "turnip-v24.zip" })
    }

    @Test
    fun `numbered suffix goes before an upper-case extension`() = runTest {
        assertEquals("Driver (1).ZIP", uniqueFileName("Driver.ZIP") { it == "Driver.ZIP" })
        assertEquals("App (1).APK", uniqueFileName("App.APK") { it == "App.APK" })
    }
}
