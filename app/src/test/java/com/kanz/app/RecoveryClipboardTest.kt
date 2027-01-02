package com.kanz.app

import android.content.ClipDescription
import com.kanz.app.ui.recoveryClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * From Android 13 the clipboard previews whatever was copied, so the recovery phrase has to be
 * marked sensitive or the words appear on screen the moment they are copied.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecoveryClipboardTest {

    private val words = (1..24).map { "word$it" }

    @Test
    fun `the copied phrase is marked sensitive on android 13 and above`() {
        val clip = recoveryClip(words, sdk = 34)

        assertEquals(words.joinToString(" "), clip.getItemAt(0).text.toString())
        assertEquals("kanz", clip.description.label.toString())
        assertEquals(true, clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
    }

    @Test
    fun `android 12 copies the same words without the flag`() {
        val clip = recoveryClip(words, sdk = 32)

        assertEquals(words.joinToString(" "), clip.getItemAt(0).text.toString())
        assertNull(clip.description.extras)
    }
}
