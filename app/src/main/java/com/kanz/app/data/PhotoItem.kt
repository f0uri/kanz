package com.kanz.app.data

import android.net.Uri

/** One photo or video on the phone, before it is encrypted and uploaded. */
data class PhotoItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val takenAt: Long,
    val isVideo: Boolean,
)
