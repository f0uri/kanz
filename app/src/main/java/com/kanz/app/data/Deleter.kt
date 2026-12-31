package com.kanz.app.data

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

/**
 * Removes originals from the phone only after the vault confirms them. On Android 11 and
 * newer the system shows its own confirmation sheet, so the app never deletes silently.
 */
object Deleter {

    fun deleteRequest(context: Context, uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
    }

    /** Older devices have no system delete sheet; the app deletes through the resolver. */
    fun deleteDirectly(context: Context, uris: List<Uri>): Int {
        var removed = 0
        for (uri in uris) {
            val result = runCatching { context.contentResolver.delete(uri, null, null) }.getOrDefault(0)
            if (result > 0) removed++
        }
        return removed
    }
}
