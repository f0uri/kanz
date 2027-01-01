package com.kanz.app.data

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Splits the sealed file into upload chunks of an exact size.
 *
 * An InputStream promises only "at least one byte" per read, so one read is not one chunk.
 * A short read taken as a whole chunk shifts every boundary after it: the chunks no longer
 * join back into the sealed stream, and the failure only shows at restore as a streaming-AEAD
 * error on a photo that has already been deleted from the phone.
 */
object ChunkReader {

    /** How many chunks [totalBytes] splits into at [chunkBytes]. An empty file still needs one. */
    fun chunkCount(totalBytes: Long, chunkBytes: Int = Uploader.CHUNK_BYTES): Int {
        if (totalBytes <= 0L) return 1
        return ((totalBytes + chunkBytes - 1) / chunkBytes).toInt()
    }

    /**
     * Reads chunk [index] exactly: a full chunk, or the exact remainder for the last one.
     * A stream that ends before the chunk is complete throws instead of returning a short
     * buffer that would be uploaded as if it were a whole chunk.
     */
    fun readChunk(
        input: InputStream,
        index: Int,
        totalBytes: Long,
        chunkBytes: Int = Uploader.CHUNK_BYTES,
    ): ByteArray {
        val offset = index.toLong() * chunkBytes
        val remaining = totalBytes - offset
        if (remaining <= 0L) throw IOException("chunk_past_end")
        val size = minOf(chunkBytes.toLong(), remaining).toInt()
        val buffer = ByteArray(size)
        DataInputStream(input).readFully(buffer)
        return buffer
    }
}
