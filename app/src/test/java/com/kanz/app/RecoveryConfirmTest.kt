package com.kanz.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.kanz.app.crypto.RecoveryPhrase
import com.kanz.app.ui.KanzTheme
import com.kanz.app.ui.RecoveryScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The confirm button starts vault creation, which runs two Argon2id hashes at 64 MiB each.
 * Two of those at once can kill the process, and a process kill cannot be caught, so the
 * button must run the work exactly once even if it is tapped twice in the same frame.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class RecoveryConfirmTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun confirmRunsOnceAndThenLocks() {
        var done = 0
        compose.setContent {
            KanzTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RecoveryScreen(
                        words = RecoveryPhrase.encode(ByteArray(32) { it.toByte() }, wordlist()),
                        busy = false,
                        onDone = { done++ },
                    )
                }
            }
        }
        compose.onNodeWithText("حفظتها على ورق").performClick()
        compose.onNodeWithText("متابعة").performClick()
        assertEquals(1, done)
        // The button locks itself until the screen leaves, so a second tap cannot start again.
        compose.onNodeWithText("متابعة").assertIsNotEnabled()
    }

    private fun wordlist(): List<String> {
        val stream = javaClass.classLoader!!.getResourceAsStream("bip39-english.txt") ?: error("wordlist missing")
        return RecoveryPhrase.loadWordlist(stream.bufferedReader().readText())
    }
}
