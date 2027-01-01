package com.kanz.app.data

/**
 * Which storage permissions this Android version actually needs.
 *
 * READ_MEDIA_IMAGES and READ_MEDIA_VIDEO only exist from API 33. On Android 8 through 12L the
 * gallery is reached through READ_EXTERNAL_STORAGE, and writing into it on 8 and 9 also needs
 * WRITE_EXTERNAL_STORAGE. Asking for the wrong set leaves the library empty and makes a restore
 * fail, so the request is chosen by API level rather than declared once.
 */
object StoragePermissions {
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val WRITE_EXTERNAL_STORAGE = "android.permission.WRITE_EXTERNAL_STORAGE"
    const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"

    /** Android 13 is where the per-media-type permissions take over. */
    const val MEDIA_PERMISSIONS_SDK = 33

    /** Android 10 made writes to the gallery go through MediaStore without a permission. */
    const val WRITE_PERMISSION_MAX_SDK = 29

    /** What is still missing, given what the device has already granted. */
    fun missing(sdk: Int, granted: (String) -> Boolean): List<String> = required(sdk).filterNot(granted)

    fun required(sdk: Int): List<String> = when {
        sdk >= MEDIA_PERMISSIONS_SDK -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO)
        sdk >= WRITE_PERMISSION_MAX_SDK -> listOf(READ_EXTERNAL_STORAGE)
        else -> listOf(READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE)
    }
}
