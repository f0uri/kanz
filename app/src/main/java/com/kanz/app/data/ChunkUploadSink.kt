package com.kanz.app.data

import java.io.IOException
import java.io.OutputStream

/**
 * Collects an encrypted stream into upload-sized chunks and hands each one over as soon as it
 * fills, so the ciphertext never has to exist on disk.
 *
 * The uploader used to write the whole source and then the whole sealed copy into the cache
 * before splitting it: a 500 MB video cost a gigabyte of cache, which the platform may delete
 * at any moment, and a process killed mid-run left both temp files behind. Here one buffer of
 * [chunkBytes] is the entire working set.
 */
class ChunkUploadSink(
    private val chunkBytes: Int = Uploader.CHUNK_BYTES,
    private val onChunk: (index: Int, chunk: ByteArray) -> String,
) : OutputStream() {

    private val buffer = ByteArray(chunkBytes)
    private var filled = 0
    private var index = 0
    private var closed = false
    private val ids = ArrayList<String>()

    /** The upload ids in chunk order, as handed back by [onChunk]. */
    val uploaded: List<String> get() = ids

    override fun write(byte: Int) {
        ensureOpen()
        buffer[filled++] = byte.toByte()
        if (filled == chunkBytes) emit()
    }

    override fun write(source: ByteArray, offset: Int, length: Int) {
        ensureOpen()
        if (offset < 0 || length < 0 || offset + length > source.size) throw IndexOutOfBoundsException()
        var position = offset
        var remaining = length
        while (remaining > 0) {
            val take = minOf(remaining, chunkBytes - filled)
            System.arraycopy(source, position, buffer, filled, take)
            filled += take
            position += take
            remaining -= take
            if (filled == chunkBytes) emit()
        }
    }

    override fun flush() = Unit

    /** Uploads the last, shorter chunk. */
    override fun close() {
        if (closed) return
        closed = true
        if (filled > 0) emit()
    }

    private fun emit() {
        ids += onChunk(index, buffer.copyOf(filled))
        index++
        filled = 0
    }

    private fun ensureOpen() {
        if (closed) throw IOException("sink_closed")
    }
}
