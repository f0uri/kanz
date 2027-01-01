package com.kanz.app.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Restore reads the stored chunks one at a time, so a large video is never assembled in memory
 * or on disk before it is decrypted.
 */
class ChunkDownloadStreamTest {

    private val stored = listOf(ByteArray(5) { 1 }, ByteArray(5) { 2 }, ByteArray(3) { 3 })

    private fun stream(fetched: MutableList<String>) = ChunkDownloadStream(listOf("a", "b", "c")) { id ->
        fetched += id
        stored[fetched.size - 1]
    }

    @Test
    fun `a chunk is fetched only when the reader needs it`() {
        val fetched = mutableListOf<String>()
        val source = stream(fetched)

        assertEquals(1, source.read())
        assertEquals(listOf("a"), fetched)

        val four = ByteArray(4)
        assertEquals(4, source.read(four, 0, 4))
        assertEquals(listOf("a"), fetched)
        assertArrayEquals(ByteArray(4) { 1 }, four)
    }

    @Test
    fun `the whole file comes back in order through small buffers`() {
        val fetched = mutableListOf<String>()
        val source = stream(fetched)
        val out = ArrayList<Byte>()

        while (true) {
            val buffer = ByteArray(2)
            val read = source.read(buffer, 0, buffer.size)
            if (read < 0) break
            for (index in 0 until read) out += buffer[index]
        }

        assertEquals(listOf("a", "b", "c"), fetched)
        assertArrayEquals(stored.reduce { joined, chunk -> joined + chunk }, out.toByteArray())
        assertEquals(13, out.size)
    }

    @Test
    fun `an empty file ends immediately without a fetch`() {
        val fetched = mutableListOf<String>()
        val source = ChunkDownloadStream(emptyList()) { id ->
            fetched += id
            ByteArray(0)
        }
        assertEquals(-1, source.read())
        assertEquals(0, source.available())
        assertEquals(emptyList<String>(), fetched)
    }
}
