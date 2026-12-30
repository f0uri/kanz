package com.kanz.app.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore

/** Reads the phone's photos and videos, newest first. Nothing here leaves the device. */
class MediaStoreSource(private val context: Context) {

    fun load(limit: Int = 300): List<PhotoItem> {
        val images = query(
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.DATE_ADDED,
            ),
            isVideo = false,
            limit = limit,
        )
        val videos = query(
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_TAKEN,
                MediaStore.Video.Media.DATE_ADDED,
            ),
            isVideo = true,
            limit = limit,
        )
        return (images + videos).sortedByDescending { it.takenAt }.take(limit)
    }

    private fun query(
        collection: android.net.Uri,
        projection: Array<String>,
        isVideo: Boolean,
        limit: Int,
    ): List<PhotoItem> {
        val items = ArrayList<PhotoItem>()
        val sort = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        context.contentResolver.query(collection, projection, null, null, sort)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val takenColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val addedColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            while (cursor.moveToNext() && items.size < limit) {
                val id = cursor.getLong(idColumn)
                val taken = if (takenColumn >= 0) cursor.getLong(takenColumn) else 0L
                val added = if (addedColumn >= 0) cursor.getLong(addedColumn) * 1000 else 0L
                items += PhotoItem(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    displayName = cursor.getString(nameColumn) ?: "",
                    mimeType = cursor.getString(mimeColumn) ?: "",
                    sizeBytes = cursor.getLong(sizeColumn),
                    takenAt = if (taken > 0) taken else added,
                    isVideo = isVideo,
                )
            }
        }
        return items
    }
}
