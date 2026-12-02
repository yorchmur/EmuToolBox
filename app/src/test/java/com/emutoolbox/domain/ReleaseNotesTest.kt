package com.emutoolbox.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseNotesTest {

    private fun resource(path: String): String = checkNotNull(javaClass.getResource(path)) { path }.readText()

    private fun names(body: String?) = extractNoteApkLinks(body).map { it.name }

    @Test
    fun `real nightly notes give the three Android APKs in note order`() {
        val tag = "v1795995219.ef22d01ad2"
        val links = extractNoteApkLinks(resource("/eden/nightly-body.md"))

        assertEquals(
            listOf(
                ReleaseAsset(
                    "Eden-Android-ef22d01ad2-standard.apk",
                    "https://nightly.eden-emu.dev/$tag/Eden-Android-ef22d01ad2-standard.apk",
                ),
                ReleaseAsset(
                    "Eden-Android-ef22d01ad2-optimized.apk",
                    "https://nightly.eden-emu.dev/$tag/Eden-Android-ef22d01ad2-optimized.apk",
                ),
                ReleaseAsset(
                    "Eden-Android-ef22d01ad2-legacy.apk",
                    "https://nightly.eden-emu.dev/$tag/Eden-Android-ef22d01ad2-legacy.apk",
                ),
            ),
            links,
        )
    }

    @Test
    fun `AppImage, zsync, ZIP, DMG and torrent links are ignored`() {
        val body = """
            [AppImage](https://nightly.eden-emu.dev/v1/Eden-Linux-amd64.AppImage)
            ([zsync](https://nightly.eden-emu.dev/v1/Eden-Linux-amd64.AppImage.zsync))
            [MSVC zip](https://nightly.eden-emu.dev/v1/Eden-Windows-x-amd64-msvc-standard.zip)
            [macOS DMG](https://nightly.eden-emu.dev/v1/Eden-macOS.dmg)
            [Torrent](https://nightly.eden-emu.dev/v1/Eden.torrent)
            [Checksum](https://nightly.eden-emu.dev/v1/Eden.apk.sha256)
        """.trimIndent()

        assertEquals(emptyList<String>(), names(body))
    }

    @Test
    fun `bare and Markdown links are both found`() {
        val body = "Get https://nightly.eden-emu.dev/v1/bare.apk or [this](https://nightly.eden-emu.dev/v1/md.apk)."

        assertEquals(listOf("bare.apk", "md.apk"), names(body))
    }

    @Test
    fun `angle-bracket and HTML links are found`() {
        val body = """<https://nightly.eden-emu.dev/v1/a.apk> <a href="https://stable.eden-emu.dev/v1/b.apk">b</a>"""

        assertEquals(listOf("a.apk", "b.apk"), names(body))
    }

    @Test
    fun `a repeated URL is kept once`() {
        val body = """
            [Standard](https://nightly.eden-emu.dev/v1/a.apk)
            [Again](https://nightly.eden-emu.dev/v1/a.apk)
            https://nightly.eden-emu.dev/v1/a.apk
        """.trimIndent()

        assertEquals(listOf("a.apk"), names(body))
    }

    @Test
    fun `upper-case APK ending is accepted`() {
        assertEquals(listOf("Eden.APK"), names("https://nightly.eden-emu.dev/v1/Eden.APK"))
    }

    @Test
    fun `the bare eden-emu dev host is accepted`() {
        assertEquals(listOf("a.apk"), names("https://eden-emu.dev/a.apk"))
    }

    @Test
    fun `hostile links are ignored`() {
        val body = """
            [1](http://nightly.eden-emu.dev/a.apk)
            [2](https://evil.com/a.apk)
            [3](https://eden-emu.dev.attacker.net/a.apk)
            [4](https://nightly.eden-emu.dev:8443/a.apk)
            [5](https://u@nightly.eden-emu.dev/a.apk)
            [6](https://nightly.eden-emu.dev/a.apk?x=1)
            [7](https://nightly.eden-emu.dev/a.apk#f)
            [8](javascript:alert(1))
            [9](https://noteden-emu.dev/a.apk)
            [10](https://nightly.eden-emu.dev/.apk)
            [ok](https://nightly.eden-emu.dev/b.apk)
        """.trimIndent()

        assertEquals(
            listOf(ReleaseAsset("b.apk", "https://nightly.eden-emu.dev/b.apk")),
            extractNoteApkLinks(body),
        )
    }

    @Test
    fun `at most 20 links are kept`() {
        val body = (1..25).joinToString("\n") { "[$it](https://nightly.eden-emu.dev/v1/app-$it.apk)" }

        val names = names(body)

        assertEquals(MAX_NOTE_LINKS, names.size)
        assertEquals((1..20).map { "app-$it.apk" }, names)
    }

    @Test
    fun `only the first 64 KiB of the notes are scanned`() {
        val body = "x".repeat(5 * 1024 * 1024 - 100) + " https://nightly.eden-emu.dev/v1/late.apk"

        assertEquals(emptyList<String>(), names(body))
    }

    @Test
    fun `a link inside the first 64 KiB is still found in huge notes`() {
        val body = "https://nightly.eden-emu.dev/v1/early.apk " + "x".repeat(5 * 1024 * 1024)

        assertEquals(listOf("early.apk"), names(body))
    }

    @Test
    fun `null or empty notes give nothing`() {
        assertEquals(emptyList<String>(), names(null))
        assertEquals(emptyList<String>(), names(""))
    }
}
