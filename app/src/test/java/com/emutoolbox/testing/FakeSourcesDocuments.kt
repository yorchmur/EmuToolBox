package com.emutoolbox.testing

import com.emutoolbox.sources.DocumentRead
import com.emutoolbox.sources.SourcesDocuments
import java.io.IOException

/** In-memory documents: records writes and serves configured reads. Unknown URIs are unreadable. */
class FakeSourcesDocuments : SourcesDocuments {
    val written = mutableMapOf<String, String>()
    val readable = mutableMapOf<String, DocumentRead>()
    var failWrites = false
    val readLimits = mutableListOf<Int>()

    override suspend fun write(uri: String, text: String) {
        if (failWrites) throw IOException("write failed")
        written[uri] = text
    }

    override suspend fun read(uri: String, maxBytes: Int): DocumentRead {
        readLimits += maxBytes
        return readable[uri] ?: DocumentRead.Unreadable
    }

    fun serve(uri: String, text: String) {
        readable[uri] = DocumentRead.Content(text)
    }
}
