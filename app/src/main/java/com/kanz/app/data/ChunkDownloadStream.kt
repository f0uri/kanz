package com.kanz.app.data

import java.io.InputStream

/**
 * Reads a stored file back one chunk at a time.
 *
 * Restore used to download every chunk into a temp file before decrypting it, so a large video
 * needed its full size in cache a second time. This stream pulls the next chunk only when the
 * decrypting reader has consumed the current one, so the working set is a single chunk.
 */
class ChunkDownloadStream(
    private val chunkIds: List<String>,
    private val fetch: (telegramFileId: String) -> ByteArray,
) : InputStream() {

    private var chunk: ByteArray = EMPTY
    private var position = 0
    private var nextChunk = 0

    override fun read(): Int {
        if (!fill()) return -1
        return chunk[position++].toInt() and 0xFF
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!fill()) return -1
        val size = minOf(length, chunk.size - position)
        System.arraycopy(chunk, position, target, offset, size)
        position += size
        return size
    }

    override fun available(): Int = chunk.size - position

    private fun fill(): Boolean {
        while (position >= chunk.size) {
            if (nextChunk >= chunkIds.size) return false
            chunk = fetch(chunkIds[nextChunk])
            nextChunk++
            position = 0
        }
        return true
    }

    private companion object {
        val EMPTY = ByteArray(0)
    }
}
