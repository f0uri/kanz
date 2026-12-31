package com.kanz.app.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
 * Rebuilds one photo from the vault: pull its chunks back through the Worker, join them,
 * decrypt the stream on the phone, and put the result into the phone's gallery. Nothing
 * here touches the network in plaintext and nothing is written before the tag verifies.
 */
class Restorer(private val context: Context) {

    suspend fun restore(
        entry: IndexEntry,
        masterKey: ByteArray,
        client: WorkerClient,
        onProgress: (downloadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> },
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val salt = Base64.getDecoder().decode(entry.salt)
            val fileKey = VaultCrypto.fileKey(masterKey, salt)
            val sealed = File.createTempFile("kanz-restore-in-", ".bin", context.cacheDir)
            val plain = File.createTempFile("kanz-restore-out-", ".bin", context.cacheDir)
            try {
                FileOutputStream(sealed).use { output ->
                    entry.chunks.forEachIndexed { index, telegramId ->
                        output.write(client.downloadChunk(telegramId))
                        onProgress(index + 1, entry.chunks.size)
                    }
                }
                FileInputStream(sealed).use { input ->
                    FileOutputStream(plain).use { output ->
                        VaultCrypto.decryptStream(fileKey, input, output, entry.fileId.toByteArray())
                    }
                }
                VaultCrypto.wipe(fileKey)
                writeToGallery(plain, entry)
            } finally {
                sealed.delete()
                plain.delete()
            }
        }
    }

    /** Puts the decrypted bytes where the phone's gallery can see them again. */
    private fun writeToGallery(file: File, entry: IndexEntry): Boolean {
        val isVideo = entry.mimeType.startsWith("video/")
        val collection = if (isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val relative = if (isVideo) "${Environment.DIRECTORY_MOVIES}/Kanz" else "${Environment.DIRECTORY_PICTURES}/Kanz"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, entry.displayName.ifBlank { defaultName(entry, isVideo) })
            put(MediaStore.MediaColumns.MIME_TYPE, entry.mimeType.ifBlank { if (isVideo) "video/mp4" else "image/jpeg" })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(collection, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { output ->
            file.inputStream().use { input -> input.copyTo(output) }
        } ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            context.contentResolver.update(uri, done, null, null)
        }
        return true
    }

    private fun defaultName(entry: IndexEntry, isVideo: Boolean): String {
        val extension = if (isVideo) "mp4" else "jpg"
        val digest = MessageDigest.getInstance("SHA-256").digest(entry.fileId.toByteArray())
        val suffix = digest.take(6).joinToString("") { "%02x".format(it) }
        return "KANZ_$suffix.$extension"
    }
}
