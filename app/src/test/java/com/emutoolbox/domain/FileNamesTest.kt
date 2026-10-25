package com.emutoolbox.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FileNamesTest {

    @Test
    fun `path traversal is stripped to the last segment`() {
        assertEquals("evil.apk", sanitizeApkFileName("../../evil.apk"))
        assertEquals("evil.apk", sanitizeApkFileName("..\\..\\evil.apk"))
        assertEquals("evil.apk", sanitizeApkFileName("/sdcard/Download/evil.apk"))
    }

    @Test
    fun `unsafe characters are replaced`() {
        assertEquals("My_App_v1.0__arm_.apk", sanitizeApkFileName("My App v1.0 (arm).apk"))
        assertEquals("a_b_c.apk", sanitizeApkFileName("a:b*c.apk"))
        assertEquals("_.apk", sanitizeApkFileName("\u0000.apk"))
    }

    @Test
    fun `leading dots are removed`() {
        assertEquals("hidden.apk", sanitizeApkFileName(".hidden.apk"))
        assertEquals("hidden.apk", sanitizeApkFileName("...hidden.apk"))
    }

    @Test
    fun `apk extension is enforced`() {
        assertEquals("app.apk", sanitizeApkFileName("app"))
        assertEquals("app.apk", sanitizeApkFileName("app.APK"))
        assertEquals("app.zip.apk", sanitizeApkFileName("app.zip"))
        assertEquals("apk.apk", sanitizeApkFileName(".apk"))
    }

    @Test
    fun `empty names fall back to a default`() {
        assertEquals("download.apk", sanitizeApkFileName(""))
        assertEquals("download.apk", sanitizeApkFileName("../"))
        assertEquals("download.apk", sanitizeApkFileName("..."))
    }

    @Test
    fun `safe names are unchanged`() {
        assertEquals("PPSSPP-v1.19-arm64-v8a.apk", sanitizeApkFileName("PPSSPP-v1.19-arm64-v8a.apk"))
    }

    @Test
    fun `existing name gets a numbered suffix`() = runTest {
        val existing = setOf("app.apk", "app (1).apk")
        assertEquals("other.apk", uniqueFileName("other.apk") { it in existing })
        assertEquals("app (2).apk", uniqueFileName("app.apk") { it in existing })
        assertEquals("solo (1).apk", uniqueFileName("solo.apk") { it == "solo.apk" })
    }
}
