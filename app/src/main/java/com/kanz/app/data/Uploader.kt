package com.kanz.app.data

import android.content.Context
import com.kanz.app.crypto.VaultCrypto
import com.kanz.app.net.WorkerClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Base64

/**
 * Encrypts one photo on the phone and streams the ciphertext straight into upload chunks.
 *
 * Nothing is written to the cache: the sealed stream goes from the source into a chunk sink that
 * uploads each 16 MiB buffer as it fills, so a large video costs one buffer instead of two full
 * copies of the file in a cache the platform may clear at any time. Nothing is deleted from the
 * phone here either: the library decides that after the index confirms the entry.
 */
class Uploader(private val context: Context) {

    companion object {
        const val CHUNK_BYTES = 16 * 1024 * 1024
    }

    /** Shared for the whole batch: the Bot API limit is per chat, not per photo. */
    private val pacer = UploadPacer()

    suspend fun upload(
        item: PhotoItem,
        masterKey: ByteArray,
        client: WorkerClient,
    ): Result<IndexEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val salt = VaultCrypto.newSalt()
            val fileKey = VaultCrypto.fileKey(masterKey, salt)
            val fileId = fileIdFor(salt)
            // The sink runs on this IO thread, so blocking it while one chunk uploads cannot
            // starve the coroutine that is waiting for that upload.
            val sink = ChunkUploadSink { index, chunk ->
                pacer.awaitSlot()
                runBlocking { client.uploadChunk(fileId, index, chunk) }
            }
            try {
                context.contentResolver.openInputStream(item.uri)?.use { input ->
                    VaultCrypto.encryptStream(fileKey, input, sink, fileId.toByteArray())
                    // Only a stream that finished encrypting has a last chunk worth uploading.
                    sink.close()
                } ?: error("cannot_open_source")
            } finally {
                VaultCrypto.wipe(fileKey)
            }

            IndexEntry(
                fileId = fileId,
                displayName = item.displayName,
                mimeType = item.mimeType,
                sizeBytes = item.sizeBytes,
                takenAt = item.takenAt,
                salt = Base64.getEncoder().encodeToString(salt),
                chunks = sink.uploaded,
                uploadedAt = System.currentTimeMillis(),
            )
        }
    }

    private fun fileIdFor(salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(salt)
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
