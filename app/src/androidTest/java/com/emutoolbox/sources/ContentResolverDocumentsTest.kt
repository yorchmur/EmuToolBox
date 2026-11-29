package com.emutoolbox.sources

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emutoolbox.domain.MAX_IMPORT_BYTES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

/** The production document I/O, over `file://` URIs, which `ContentResolver` opens like picker URIs. */
@RunWith(AndroidJUnit4::class)
class ContentResolverDocumentsTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val documents = ContentResolverDocuments(context, Dispatchers.IO)
    private val dir = File(context.cacheDir, "documents-test").apply { mkdirs() }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun file(name: String) = File(dir, name)

    private fun uri(file: File) = Uri.fromFile(file).toString()

    @Test
    fun writeReplacesTheContentAndReadReturnsIt() = runTest {
        val target = file("sources.json").apply { writeText("an older, longer file that must not leave a tail behind") }

        documents.write(uri(target), "{\"név\": \"PPSSPP\"}")

        assertEquals("{\"név\": \"PPSSPP\"}", target.readText())
        assertEquals(DocumentRead.Content("{\"név\": \"PPSSPP\"}"), documents.read(uri(target), MAX_IMPORT_BYTES))
    }

    @Test
    fun fileAtTheLimitIsRead() = runTest {
        val target = file("limit.json").apply { writeBytes(ByteArray(MAX_IMPORT_BYTES) { 'a'.code.toByte() }) }

        val read = documents.read(uri(target), MAX_IMPORT_BYTES)

        assertTrue(read is DocumentRead.Content)
        assertEquals(MAX_IMPORT_BYTES, (read as DocumentRead.Content).text.length)
    }

    @Test
    fun oversizedFileIsTooLarge() = runTest {
        val target = file("big.json").apply { writeBytes(ByteArray(5 * 1024 * 1024) { 'a'.code.toByte() }) }

        assertEquals(DocumentRead.TooLarge, documents.read(uri(target), MAX_IMPORT_BYTES))
    }

    /** One byte over the limit is already too large. */
    @Test
    fun oneBytePastTheLimitIsTooLarge() = runTest {
        val target = file("over.json").apply { writeBytes(ByteArray(MAX_IMPORT_BYTES + 1) { 'a'.code.toByte() }) }

        assertEquals(DocumentRead.TooLarge, documents.read(uri(target), MAX_IMPORT_BYTES))
    }

    @Test
    fun byteOrderMarkIsDropped() = runTest {
        val target = file("bom.json").apply { writeBytes(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "{}".toByteArray()) }

        assertEquals(DocumentRead.Content("{}"), documents.read(uri(target), MAX_IMPORT_BYTES))
    }

    @Test
    fun malformedUtf8IsUnreadable() = runTest {
        val target = file("latin1.json").apply { writeBytes(byteArrayOf('{'.code.toByte(), 0xE9.toByte(), '}'.code.toByte())) }

        assertEquals(DocumentRead.Unreadable, documents.read(uri(target), MAX_IMPORT_BYTES))
    }

    @Test
    fun missingFileIsUnreadable() = runTest {
        assertEquals(DocumentRead.Unreadable, documents.read(uri(file("missing.json")), MAX_IMPORT_BYTES))
        assertEquals(DocumentRead.Unreadable, documents.read("content://com.emutoolbox.nothing/doc/1", MAX_IMPORT_BYTES))
    }

    @Test
    fun unwritableLocationThrowsIOException() = runTest {
        try {
            documents.write(uri(File(file("no-such-dir"), "sources.json")), "{}")
            fail("Expected an IOException")
        } catch (_: IOException) {
        }
        try {
            documents.write("content://com.emutoolbox.nothing/doc/1", "{}")
            fail("Expected an IOException")
        } catch (_: IOException) {
        }
    }
}
