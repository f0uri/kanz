package com.kanz.app.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream

/**
 * The uploader must cut the sealed file into exact chunks even when the stream under it
 * returns short reads, which the InputStream contract allows at any time.
 */
class ChunkReaderTest {

    /** Hands back at most [maxPerRead] bytes per read, the way a socket or a provider stream may. */
    private class ShortReadStream(
        private val source: ByteArray,
        private val maxPerRead: Int,
    ) : InputStream() {
        private var position = 0

        override fun read(): Int {
            if (position >= source.size) return -1
            return source[position++].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (position >= source.size) return -1
            val size = minOf(maxPerRead, length, source.size - position)
            System.arraycopy(source, position, buffer, offset, size)
            position += size
            return size
        }
    }

    @Test
    fun `short reads still give exact chunks that reassemble to the original`() {
        val original = ByteArray(23) { (it * 7 + 3).toByte() }
        val chunkBytes = 7
        val stream = ShortReadStream(original, maxPerRead = 3)
        val total = original.size.toLong()

        val chunks = ArrayList<ByteArray>()
        for (index in 0 until ChunkReader.chunkCount(total, chunkBytes)) {
            chunks += ChunkReader.readChunk(stream, index, total, chunkBytes)
        }

        assertEquals(4, chunks.size)
        assertEquals(listOf(7, 7, 7, 2), chunks.map { it.size })
        assertArrayEquals(original, chunks.reduce { joined, chunk -> joined + chunk })
        assertEquals(-1, stream.read())
    }

    @Test
    fun `a single read is never taken as a whole chunk`() {
        val original = ByteArray(10) { it.toByte() }
        val stream = ShortReadStream(original, maxPerRead = 1)
        val first = ChunkReader.readChunk(stream, 0, original.size.toLong(), chunkBytes = 4)
        assertEquals(4, first.size)
        assertArrayEquals(original.copyOfRange(0, 4), first)
    }

    @Test
    fun `a stream that ends early fails instead of uploading a short chunk`() {
        val stream = ShortReadStream(ByteArray(10), maxPerRead = 7)
        ChunkReader.readChunk(stream, 0, totalBytes = 20, chunkBytes = 7)
        try {
            ChunkReader.readChunk(stream, 1, totalBytes = 20, chunkBytes = 7)
            throw AssertionError("a truncated stream must not produce a chunk")
        } catch (expected: EOFException) {
            // The upload fails here, before any entry reaches the index.
        }
    }

    @Test
    fun `reading past the end of the stream is refused`() {
        val stream = ByteArrayInputStream(ByteArray(4))
        try {
            ChunkReader.readChunk(stream, index = 1, totalBytes = 4, chunkBytes = 4)
            throw AssertionError("there is no second chunk in four bytes")
        } catch (expected: IOException) {
            assertEquals("chunk_past_end", expected.message)
        }
    }

    @Test
    fun `the chunk count covers the real chunk size`() {
        val chunk = Uploader.CHUNK_BYTES.toLong()
        assertEquals(1, ChunkReader.chunkCount(0))
        assertEquals(1, ChunkReader.chunkCount(1))
        assertEquals(1, ChunkReader.chunkCount(chunk))
        assertEquals(2, ChunkReader.chunkCount(chunk + 1))
        assertEquals(3, ChunkReader.chunkCount(chunk * 2 + 5))
    }
}
