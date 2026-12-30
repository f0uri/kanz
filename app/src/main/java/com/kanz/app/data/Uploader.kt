package com.kanz.app.data

import android.content.Context
import android.net.Uri
import com.kanz.app.crypto.VaultCrypto
import com.kanz.app.net.WorkerClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Base64

/**
 * Encrypts one photo on the phone, splits the ciphertext into chunks the Worker can carry,
 * uploads them, and only then reports success. Nothing is deleted from the phone here: the
 * library decides that after the index confirms the entry.
 */
class Uploader(private val context: Context) {

    companion object {
        const val CHUNK_BYTES = 16 * 1024 * 1024
    }

    suspend fun upload(
        item: PhotoItem,
        masterKey: ByteArray,
        client: WorkerClient,
        onProgress: (uploadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> },
    ): Result<IndexEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val salt = VaultCrypto.newSalt()
            val fileKey = VaultCrypto.fileKey(masterKey, salt)
            val fileId = fileIdFor(salt)
            val plain = File.createTempFile("kanz-in-", ".bin", context.cacheDir)
            val sealed = File.createTempFile("kanz-out-", ".bin", context.cacheDir)
            try {
                context.contentResolver.openInputStream(item.uri)?.use { input ->
                    FileOutputStream(plain).use { output -> input.copyTo(output) }
                } ?: error("cannot_open_source")

                FileInputStream(plain).use { input ->
                    FileOutputStream(sealed).use { output ->
                        VaultCrypto.encryptStream(fileKey, input, output, fileId.toByteArray())
                    }
                }

                val total = ((sealed.length() + CHUNK_BYTES - 1) / CHUNK_BYTES).toInt().coerceAtLeast(1)
                val telegramIds = ArrayList<String>(total)
                val buffer = ByteArray(CHUNK_BYTES)
                FileInputStream(sealed).use { input ->
                    for (index in 0 until total) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        val chunk = if (read == buffer.size) buffer.copyOf() else buffer.copyOf(read)
                        telegramIds += client.uploadChunk(fileId, index, chunk)
                        onProgress(index + 1, total)
                    }
                }
                VaultCrypto.wipe(fileKey)

                IndexEntry(
                    fileId = fileId,
                    displayName = item.displayName,
                    mimeType = item.mimeType,
                    sizeBytes = item.sizeBytes,
                    takenAt = item.takenAt,
                    salt = Base64.getEncoder().encodeToString(salt),
                    chunks = telegramIds,
                    uploadedAt = System.currentTimeMillis(),
                )
            } finally {
                plain.delete()
                sealed.delete()
            }
        }
    }

    private fun fileIdFor(salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(salt)
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
