package com.emutoolbox.sources

import android.content.Context
import androidx.core.net.toUri
import com.emutoolbox.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import javax.inject.Inject

sealed interface DocumentRead {
    data class Content(val text: String) : DocumentRead

    /** The document is larger than the limit; at most limit + 1 bytes were read. */
    data object TooLarge : DocumentRead

    /** The document could not be opened or read, or is not UTF-8 text. */
    data object Unreadable : DocumentRead
}

/** Reads and writes the documents the user picks, keyed by their URI strings. */
interface SourcesDocuments {
    /** Replaces the document's content with [text] as UTF-8. Throws `IOException` when it cannot be written. */
    suspend fun write(uri: String, text: String)

    suspend fun read(uri: String, maxBytes: Int): DocumentRead
}

/** U+FEFF, which some editors put at the start of UTF-8 files. */
private val BYTE_ORDER_MARK = Char(0xFEFF).toString()

/** [SourcesDocuments] over the Storage Access Framework URIs the system pickers return. */
class ContentResolverDocuments @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) : SourcesDocuments {
    override suspend fun write(uri: String, text: String) = withContext(io) {
        try {
            val stream = context.contentResolver.openOutputStream(uri.toUri(), "wt")
                ?: throw IOException("No output stream for the document")
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        } catch (e: SecurityException) {
            throw IOException("No permission to write the document", e)
        } catch (e: IllegalArgumentException) {
            throw IOException("Unsupported document", e)
        }
    }

    override suspend fun read(uri: String, maxBytes: Int): DocumentRead = withContext(io) {
        try {
            val stream = context.contentResolver.openInputStream(uri.toUri()) ?: return@withContext DocumentRead.Unreadable
            val bytes = stream.use { readAtMost(it, maxBytes + 1) }
            if (bytes.size > maxBytes) DocumentRead.TooLarge else DocumentRead.Content(decodeUtf8(bytes))
        } catch (_: IOException) {
            // Includes FileNotFoundException and CharacterCodingException.
            DocumentRead.Unreadable
        } catch (_: SecurityException) {
            DocumentRead.Unreadable
        } catch (_: IllegalArgumentException) {
            DocumentRead.Unreadable
        }
    }

    /** Strict UTF-8: malformed bytes throw [CharacterCodingException] instead of becoming U+FFFD. A BOM is dropped. */
    private fun decodeUtf8(bytes: ByteArray): String {
        val text = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
        return text.removePrefix(BYTE_ORDER_MARK)
    }
}

/**
 * Reads [stream] until its end or until [limit] bytes, whichever comes first, so an oversized document
 * is never loaded whole. Callers pass their maximum plus one to tell "at the maximum" from "over it".
 */
internal fun readAtMost(stream: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (out.size() < limit) {
        val n = stream.read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}
