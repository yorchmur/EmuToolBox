package com.emutoolbox.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkSelectorTest {

    private fun assets(vararg names: String) = names.map { ReleaseAsset(it, "https://example.com/$it") }

    private fun select(abis: List<String>, vararg names: String): String? = selectApk(assets(*names), abis)?.name

    @Test
    fun `asset matching the primary ABI is chosen`() {
        assertEquals(
            "app-arm64-v8a.apk",
            select(listOf("arm64-v8a", "armeabi-v7a"), "app-armeabi-v7a.apk", "app-universal.apk", "app-arm64-v8a.apk"),
        )
    }

    @Test
    fun `only the primary ABI counts`() {
        assertEquals(
            "app-universal.apk",
            select(listOf("arm64-v8a", "armeabi-v7a"), "app-armeabi-v7a.apk", "app-universal.apk"),
        )
    }

    @Test
    fun `ABI aliases match`() {
        assertEquals("ppsspp_aarch64.apk", select(listOf("arm64-v8a"), "ppsspp_x86.apk", "ppsspp_aarch64.apk"))
        assertEquals("app-arm64.apk", select(listOf("arm64-v8a"), "app-universal.apk", "app-arm64.apk"))
        assertEquals("app-armv7.apk", select(listOf("armeabi-v7a"), "app-arm64.apk", "app-armv7.apk"))
        assertEquals("app-x86-64.apk", select(listOf("x86_64"), "app-arm64.apk", "app-x86-64.apk"))
    }

    @Test
    fun `x86 does not match x86_64`() {
        assertEquals("app-x86.apk", select(listOf("x86"), "app-x86_64.apk", "app-x86.apk"))
        assertEquals("app-universal.apk", select(listOf("x86"), "app-x86_64.apk", "app-universal.apk"))
        assertEquals("app-x86_64.apk", select(listOf("x86_64"), "app-x86.apk", "app-x86_64.apk"))
    }

    @Test
    fun `universal is the fallback`() {
        assertEquals("app-universal.apk", select(listOf("x86_64"), "app-arm64-v8a.apk", "app-universal.apk"))
        assertEquals("App-Universal-Release.apk", select(emptyList(), "app-arm64-v8a.apk", "App-Universal-Release.apk"))
    }

    @Test
    fun `no APK fits when none matches the ABI or says universal`() {
        assertNull(select(listOf("riscv64"), "notes.txt", "first.apk", "second.apk"))
        assertNull(select(listOf("arm64-v8a"), "app.apk"))
    }

    @Test
    fun `non-APK assets are ignored`() {
        assertNull(select(listOf("arm64-v8a"), "source-arm64-v8a.zip", "app-arm64-v8a.apk.sha256", "app.APK"))
        assertEquals(
            "app-universal.APK",
            select(listOf("arm64-v8a"), "source-arm64-v8a.zip", "app-arm64-v8a.apk.sha256", "app-universal.APK"),
        )
        assertEquals(
            listOf("app.APK"),
            candidates(false, "source-arm64-v8a.zip", "app-arm64-v8a.apk.sha256", "app.APK"),
        )
    }

    @Test
    fun `no APK means nothing to download`() {
        assertNull(select(listOf("arm64-v8a"), "Source code.zip", "Source code.tar.gz"))
        assertNull(select(listOf("arm64-v8a")))
    }

    private fun candidates(isDrivers: Boolean, vararg names: String): List<String> =
        downloadCandidates(assets(*names), isDrivers, listOf("arm64-v8a")).map { it.name }

    @Test
    fun `non-drivers source gets only the selected APK and ignores ZIPs`() {
        assertEquals(
            listOf("app-arm64-v8a.apk"),
            candidates(false, "driver.zip", "app-universal.apk", "app-arm64-v8a.apk"),
        )
        assertEquals(emptyList<String>(), candidates(false, "driver.zip"))
    }

    @Test
    fun `non-drivers source with a universal APK gets only that one`() {
        assertEquals(listOf("app-universal.apk"), candidates(false, "app-x86_64.apk", "app-universal.apk"))
    }

    @Test
    fun `Eden's four APKs on an arm64 device are all offered in order`() {
        val eden = arrayOf(
            "Eden-Android-v0.2.1-chromeos.apk",
            "Eden-Android-v0.2.1-legacy.apk",
            "Eden-Android-v0.2.1-optimized.apk",
            "Eden-Android-v0.2.1-standard.apk",
        )
        assertEquals(eden.toList(), candidates(false, *eden, "Eden-Windows-v0.2.1-amd64-msvc-standard.zip"))
    }

    @Test
    fun `a single APK is offered on its own`() {
        assertEquals(listOf("app.apk"), candidates(false, "app.apk"))
    }

    @Test
    fun `ZIPs are still ignored without the Drivers tag when several APKs are offered`() {
        assertEquals(listOf("a.apk", "b.apk"), candidates(false, "a.apk", "extras.zip", "b.apk"))
    }

    @Test
    fun `two unlabelled GitHub APKs are both offered`() {
        assertEquals(listOf("app-full.apk", "app-lite.apk"), candidates(false, "app-full.apk", "app-lite.apk"))
    }

    @Test
    fun `drivers source gets every APK and ZIP in order`() {
        assertEquals(
            listOf("turnip-a7xx.zip", "tool.apk", "turnip-a6xx.zip"),
            candidates(true, "turnip-a7xx.zip", "tool.apk", "turnip-a6xx.zip"),
        )
    }

    @Test
    fun `drivers source ignores other archives and checksums`() {
        assertEquals(
            listOf("driver.zip"),
            candidates(true, "driver.7z", "driver.zip", "driver.zip.sha256"),
        )
        assertEquals(emptyList<String>(), candidates(true, "driver.7z"))
    }

    @Test
    fun `ZIP match ignores case`() {
        assertTrue(isZip("Driver.ZIP"))
        assertFalse(isZip("driver.zip.sha256"))
        assertEquals(listOf("Driver.ZIP"), candidates(true, "Driver.ZIP"))
    }
}
