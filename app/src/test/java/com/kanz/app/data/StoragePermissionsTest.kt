package com.kanz.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The app shipped with only the API 33 media permissions declared and nothing requested at
 * runtime, so on Android 8 to 12L the library came back empty and a restore could not insert.
 */
class StoragePermissionsTest {

    @Test
    fun `the runtime request follows the API level`() {
        assertEquals(
            listOf(StoragePermissions.READ_EXTERNAL_STORAGE, StoragePermissions.WRITE_EXTERNAL_STORAGE),
            StoragePermissions.required(26),
        )
        assertEquals(
            listOf(StoragePermissions.READ_EXTERNAL_STORAGE, StoragePermissions.WRITE_EXTERNAL_STORAGE),
            StoragePermissions.required(28),
        )
        assertEquals(listOf(StoragePermissions.READ_EXTERNAL_STORAGE), StoragePermissions.required(29))
        assertEquals(listOf(StoragePermissions.READ_EXTERNAL_STORAGE), StoragePermissions.required(32))
        assertEquals(
            listOf(StoragePermissions.READ_MEDIA_IMAGES, StoragePermissions.READ_MEDIA_VIDEO),
            StoragePermissions.required(33),
        )
        assertEquals(
            listOf(StoragePermissions.READ_MEDIA_IMAGES, StoragePermissions.READ_MEDIA_VIDEO),
            StoragePermissions.required(36),
        )
    }

    @Test
    fun `missing reports only what the device has not granted`() {
        assertEquals(
            listOf(StoragePermissions.WRITE_EXTERNAL_STORAGE),
            StoragePermissions.missing(26) { it == StoragePermissions.READ_EXTERNAL_STORAGE },
        )
        assertEquals(emptyList<String>(), StoragePermissions.missing(33) { true })
        assertEquals(
            listOf(StoragePermissions.READ_MEDIA_IMAGES, StoragePermissions.READ_MEDIA_VIDEO),
            StoragePermissions.missing(33) { false },
        )
    }

    @Test
    fun `every permission the app can ask for is declared`() {
        val declared = declaredPermissions()
        val asked = (26..36).flatMap { StoragePermissions.required(it) }.toSet()
        for (permission in asked) {
            assertTrue("$permission is requested but not declared", declared.containsKey(permission))
        }
    }

    @Test
    fun `the legacy permissions stop applying where they are no longer granted`() {
        val declared = declaredPermissions()
        assertEquals("32", declared[StoragePermissions.READ_EXTERNAL_STORAGE])
        assertEquals("29", declared[StoragePermissions.WRITE_EXTERNAL_STORAGE])
        // The media permissions are the only path from API 33 on, so they carry no ceiling.
        assertTrue(declared.containsKey(StoragePermissions.READ_MEDIA_IMAGES))
        assertTrue(declared.containsKey(StoragePermissions.READ_MEDIA_VIDEO))
        assertNull(declared[StoragePermissions.READ_MEDIA_IMAGES])
        assertNull(declared[StoragePermissions.READ_MEDIA_VIDEO])
    }

    /** Permission name to its maxSdkVersion, which is null when it has none. */
    private fun declaredPermissions(): Map<String, String?> {
        val manifest = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml"))
            .firstOrNull { it.exists() }
            ?: error("AndroidManifest.xml not found from ${File(".").absolutePath}")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest)
        val nodes = document.getElementsByTagName("uses-permission")
        val declared = LinkedHashMap<String, String?>()
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as Element
            val name = element.getAttribute("android:name")
            val ceiling = element.getAttribute("android:maxSdkVersion")
            declared[name] = ceiling.ifBlank { null }
        }
        return declared
    }
}
