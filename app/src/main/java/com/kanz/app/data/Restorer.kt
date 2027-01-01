package com.kanz.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.kanz.app.crypto.VaultCrypto
import com.kanz.app.net.WorkerClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Base64

/**
 * Rebuilds one photo from the vault: pulls its chunks back through the Worker, decrypts the
 * stream on the phone, and writes the result into the phone's gallery.
 *
 * The chunks are decrypted straight into the gallery entry, one chunk in memory at a time, so a
 * large video never needs its own size in cache. Nothing here touches the network in plaintext,
 * and an entry that fails its tag is removed instead of left half-written in the gallery.
 */
class Restorer(private val context: Context) {

    suspend fun restore(
        entry: IndexEntry,
        masterKey: ByteArray,
        client: WorkerClient,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val salt = Base64.getDecoder().decode(entry.salt)
            val fileKey = VaultCrypto.fileKey(masterKey, salt)
            try {
                val uri = insertGalleryEntry(entry) ?: error("gallery_insert_failed")
                try {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        val source = ChunkDownloadStream(entry.chunks) { telegramFileId ->
                            runBlocking { client.downloadChunk(telegramFileId) }
                        }
                        VaultCrypto.decryptStream(fileKey, source, output, entry.fileId.toByteArray())
                    } ?: error("gallery_open_failed")
                    markGalleryEntryVisible(uri)
                    true
                } catch (failure: Throwable) {
                    // A photo that did not verify must not survive as a broken entry.
                    runCatching { context.contentResolver.delete(uri, null, null) }
                    throw failure
                }
            } finally {
                VaultCrypto.wipe(fileKey)
            }
        }
    }

    /** Reserves the gallery entry the decrypted stream will be written into. */
    private fun insertGalleryEntry(entry: IndexEntry): Uri? {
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
        return context.contentResolver.insert(collection, values)
    }

    /** Lets the gallery see the finished file. */
    private fun markGalleryEntryVisible(uri: Uri) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        context.contentResolver.update(uri, done, null, null)
    }

    private fun defaultName(entry: IndexEntry, isVideo: Boolean): String {
        val extension = if (isVideo) "mp4" else "jpg"
        val digest = MessageDigest.getInstance("SHA-256").digest(entry.fileId.toByteArray())
        val suffix = digest.take(6).joinToString("") { "%02x".format(it) }
        return "KANZ_$suffix.$extension"
    }
}
