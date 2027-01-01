package com.kanz.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import com.kanz.app.crypto.RecoveryPhrase
import com.kanz.app.ui.KanzTheme
import com.kanz.app.ui.LibraryScreen
import com.kanz.app.ui.LinkScreen
import com.kanz.app.ui.PassphraseScreen
import com.kanz.app.ui.RecoveryScreen
import com.kanz.app.ui.SettingsScreen
import com.kanz.app.ui.UnlockScreen
import com.kanz.app.ui.WelcomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every screen on the JVM so the UI can be compared with the approved design page
 * before anything reaches a phone. PNGs land in app/build/screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rSA-w411dp-h891dp-xhdpi")
class ScreenShots {

    @get:Rule
    val compose = createComposeRule()

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            KanzTheme { content() }
        }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun welcome() = shoot("01-welcome") { WelcomeScreen(busy = false, message = null, onSignIn = {}) }

    @Test
    fun passphrase() = shoot("02-passphrase") { PassphraseScreen(onContinue = {}) }

    @Test
    fun recovery() = shoot("03-recovery") {
        RecoveryScreen(words = RecoveryPhrase.encode(ByteArray(32) { it.toByte() }, wordlist()), busy = false, onDone = {})
    }

    @Test
    fun unlock() = shoot("04-unlock") { UnlockScreen(busy = false, error = null, onPassphrase = {}, onRecoveryPhrase = {}) }

    @Test
    fun link() = shoot("05-link") { LinkScreen(code = "482913", busy = false, onRetry = {}, onContinue = {}) }

    @Test
    fun library() = shoot("06-library") {
        LibraryScreen(
            photos = emptyList(),
            localBytes = 2_400_000_000,
            cloudBytes = 18L * 1024 * 1024 * 1024,
            cloudCount = 3482,
            uploadProgress = 15 to 24,
            restoreProgress = null,
            update = null,
            onUpload = {},
            onRestore = {},
            onOpenUpdate = {},
            onOpenSettings = {},
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w411dp-h891dp-xhdpi")
    fun settingsEnglish() = shoot("08-settings-en") {
        SettingsScreen(version = "1.0.7", cloudCount = 3482, onSignOut = {}, onForgetPhone = {}, onBack = {})
    }

    @Test
    fun upload() = shoot("09-upload") {
        LibraryScreen(
            photos = emptyList(),
            localBytes = 2_400_000_000,
            cloudBytes = 18L * 1024 * 1024 * 1024,
            cloudCount = 3482,
            uploadProgress = 18 to 24,
            restoreProgress = null,
            update = null,
            onUpload = {},
            onRestore = {},
            onOpenUpdate = {},
            onOpenSettings = {},
        )
    }

    @Test
    fun restore() = shoot("10-restore") {
        LibraryScreen(
            photos = emptyList(),
            localBytes = 2_400_000_000,
            cloudBytes = 18L * 1024 * 1024 * 1024,
            cloudCount = 3482,
            uploadProgress = null,
            restoreProgress = 900 to 3482,
            update = null,
            onUpload = {},
            onRestore = {},
            onOpenUpdate = {},
            onOpenSettings = {},
        )
    }

    @Test
    fun settings() = shoot("07-settings") {
        SettingsScreen(version = "1.0.6", cloudCount = 3482, onSignOut = {}, onForgetPhone = {}, onBack = {})
    }

    @Test
    fun uploadFailed() = shoot("11-upload-failed") {
        LibraryScreen(
            photos = emptyList(),
            localBytes = 2_400_000_000,
            cloudBytes = 18L * 1024 * 1024 * 1024,
            cloudCount = 3482,
            uploadProgress = null,
            restoreProgress = null,
            update = null,
            notice = androidx.compose.ui.res.stringResource(R.string.upload_failed),
            onUpload = {},
            onRestore = {},
            onOpenUpdate = {},
            onOpenSettings = {},
        )
    }

    @Test
    fun permissionDenied() = shoot("12-permission-denied") {
        LibraryScreen(
            photos = emptyList(),
            localBytes = 0,
            cloudBytes = 18L * 1024 * 1024 * 1024,
            cloudCount = 0,
            uploadProgress = null,
            restoreProgress = null,
            update = null,
            permissionDenied = true,
            onUpload = {},
            onRestore = {},
            onOpenUpdate = {},
            onOpenSettings = {},
            onOpenSystemSettings = {},
        )
    }

    private fun wordlist(): List<String> {
        val stream = javaClass.classLoader!!.getResourceAsStream("bip39-english.txt") ?: error("wordlist missing")
        return RecoveryPhrase.loadWordlist(stream.bufferedReader().readText())
    }
}
