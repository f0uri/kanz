package com.kanz.app.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The sealed stream is uploaded as it is produced: each chunk is handed over when its buffer
 * fills, and the sink never holds more than one chunk.
 */
class ChunkUploadSinkTest {

    private val chunkBytes = 8

    @Test
    fun `chunks are handed over as they fill and never exceed the chunk size`() {
        val handed = ArrayList<ByteArray>()
        val sink = ChunkUploadSink(chunkBytes) { index, chunk ->
            handed += chunk
            "id-$index"
        }
        val payload = ByteArray(21) { it.toByte() }

        // Awkward piece sizes, the way an encrypting stream writes.
        var position = 0
        for (step in listOf(3, 1, 5, 4, 8)) {
            sink.write(payload, position, step)
            position += step
        }
        sink.close()

        assertEquals(listOf(8, 8, 5), handed.map { it.size })
        assertTrue(handed.all { it.size <= chunkBytes })
        assertArrayEquals(payload, handed.reduce { joined, chunk -> joined + chunk })
        assertEquals(listOf("id-0", "id-1", "id-2"), sink.uploaded)
    }

    @Test
    fun `single byte writes still produce full chunks`() {
        val handed = ArrayList<ByteArray>()
        val sink = ChunkUploadSink(chunkBytes) { index, chunk ->
            handed += chunk
            "id-$index"
        }
        for (value in 0 until 17) sink.write(value)
        sink.close()

        assertEquals(listOf(8, 8, 1), handed.map { it.size })
    }

    @Test
    fun `an upload that never finished leaves no trailing chunk behind`() {
        val handed = ArrayList<ByteArray>()
        val sink = ChunkUploadSink(chunkBytes) { index, chunk ->
            handed += chunk
            "id-$index"
        }
        sink.write(ByteArray(5) { 7 })

        // Encryption failed: the sink is not closed, so the half-filled buffer is never uploaded.
        assertEquals(0, handed.size)
        assertEquals(emptyList<String>(), sink.uploaded)
    }

    @Test
    fun `writing after close is refused`() {
        val sink = ChunkUploadSink(chunkBytes) { index, _ -> "id-$index" }
        sink.close()
        try {
            sink.write(1)
            throw AssertionError("a closed sink must not accept bytes")
        } catch (expected: IOException) {
            assertEquals("sink_closed", expected.message)
        }
    }
}
