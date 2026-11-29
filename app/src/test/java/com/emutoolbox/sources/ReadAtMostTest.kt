package com.emutoolbox.sources

import com.emutoolbox.domain.MAX_IMPORT_BYTES
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.InputStream

class ReadAtMostTest {
    /** Serves [size] bytes of `a` and counts how many were taken. */
    private class CountingStream(private val size: Long) : InputStream() {
        var served = 0L

        override fun read(): Int = if (served < size) { served++; 'a'.code } else -1

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (served >= size) return -1
            val n = minOf(len.toLong(), size - served).toInt()
            b.fill('a'.code.toByte(), off, off + n)
            served += n
            return n
        }
    }

    @Test
    fun `a 5 MiB stream is read only one byte past the import limit`() {
        val stream = CountingStream(5L * 1024 * 1024)

        val bytes = readAtMost(stream, MAX_IMPORT_BYTES + 1)

        assertEquals(MAX_IMPORT_BYTES + 1, bytes.size)
        assertEquals(MAX_IMPORT_BYTES + 1L, stream.served)
    }

    @Test
    fun `a stream at the limit is read whole`() {
        val stream = CountingStream(MAX_IMPORT_BYTES.toLong())

        assertEquals(MAX_IMPORT_BYTES, readAtMost(stream, MAX_IMPORT_BYTES + 1).size)
    }

    @Test
    fun `a short stream is read whole`() {
        assertEquals("{}", String(readAtMost("{}".byteInputStream(), MAX_IMPORT_BYTES + 1)))
        assertEquals(0, readAtMost(InputStream.nullInputStream(), MAX_IMPORT_BYTES + 1).size)
    }
}
