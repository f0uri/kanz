package com.kanz.app.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kanz.app.R
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.fragment.app.FragmentActivity
import com.kanz.app.BuildConfig
import com.kanz.app.KanzApp
import com.kanz.app.crypto.RecoveryPhrase
import com.kanz.app.crypto.VaultCrypto
import com.kanz.app.data.Deleter
import com.kanz.app.data.MediaStoreSource
import com.kanz.app.data.PhotoItem
import com.kanz.app.data.StoragePermissions
import com.kanz.app.data.Updater
import com.kanz.app.data.VaultSession
import com.kanz.app.net.IndexConflictException
import com.kanz.app.net.WorkerClient
import kotlinx.coroutines.launch
import java.io.File

private sealed interface Stage {
    data object Locked : Stage
    data object Welcome : Stage
    data object Passphrase : Stage
    data class Recovery(val passphrase: CharArray, val words: List<String>, val masterKey: ByteArray) : Stage
    data object Unlock : Stage
    data object Link : Stage
    data object Library : Stage
    data object Settings : Stage
}

/** The storage permissions this device has not granted yet. */
private fun missingMediaPermissions(activity: android.app.Activity): List<String> =
    StoragePermissions.missing(Build.VERSION.SDK_INT) { permission ->
        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
    }

@Composable
fun AppRoot() {
    val activity = LocalContext.current as FragmentActivity
    val context = activity as android.content.Context
    val scope = rememberCoroutineScope()
    val session = remember { VaultSession(activity.applicationContext) }
    val client = remember { WorkerClient(BuildConfig.WORKER_BASE_URL) }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }

    val crashFile = remember { File(activity.filesDir, KanzApp.CRASH_FILE) }
    var crashReport by remember { mutableStateOf(if (crashFile.exists()) crashFile.readText() else null) }
    var stage by remember { mutableStateOf<Stage>(Stage.Locked) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val hasLocalVault = session.unlockFromDevice()
        if (hasLocalVault) session.loadIndexFromDisk()
        promptUnlock(
            activity = activity,
            onUnlocked = { stage = if (hasLocalVault) Stage.Library else Stage.Welcome },
            onCancelled = { stage = if (hasLocalVault) Stage.Library else Stage.Welcome },
        )
    }

    run {
        if (crashReport != null) {
            CrashScreen(
                report = crashReport.orEmpty(),
                onDismiss = {
                    crashFile.delete()
                    crashReport = null
                },
            )
            return@run
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (val current = stage) {
                Stage.Locked -> LockedBody()

                Stage.Welcome -> WelcomeScreen(
                    busy = busy,
                    message = message,
                    onSignIn = {
                        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) {
                            message = context.getString(R.string.login_settings_incomplete)
                            return@WelcomeScreen
                        }
                        busy = true
                        message = null
                        scope.launch {
                            val result = signInWithGoogle(activity, BuildConfig.GOOGLE_WEB_CLIENT_ID)
                            busy = false
                            result.fold(
                                onSuccess = { token ->
                                    client.setToken(token)
                                    val existing = runCatching { client.getWrappedKey() }.getOrNull()
                                    stage = if (existing != null) Stage.Unlock else Stage.Passphrase
                                },
                                onFailure = { message = context.getString(R.string.login_failed) },
                            )
                        }
                    },
                )

                Stage.Passphrase -> PassphraseScreen(onContinue = { passphrase ->
                    val master = VaultCrypto.newMasterKey()
                    val words = RecoveryPhrase.encode(master, session.wordlist())
                    stage = Stage.Recovery(passphrase, words, master)
                })

                is Stage.Recovery -> RecoveryScreen(
                    words = current.words,
                    busy = busy,
                    onDone = {
                        busy = true
                        scope.launch {
                            val done = session.createVault(current.masterKey, current.passphrase, current.words, client)
                            busy = false
                            if (done.isSuccess) {
                                stage = Stage.Link
                            } else {
                                val reason = done.exceptionOrNull()?.message?.take(120)
                                message = if (reason.isNullOrBlank()) context.getString(R.string.vault_create_failed) else reason
                                stage = Stage.Welcome
                            }
                        }
                    },
                )

                Stage.Unlock -> {
                    var unlocking by remember { mutableStateOf(false) }
                    var error by remember { mutableStateOf<String?>(null) }
                    UnlockScreen(
                        busy = unlocking,
                        error = error,
                        onPassphrase = { passphrase ->
                            unlocking = true
                            error = null
                            scope.launch {
                                val done = session.unlockWithPassphrase(passphrase, client)
                                unlocking = false
                                if (done.isSuccess) {
                                    session.loadIndex(client)
                                    stage = Stage.Library
                                } else {
                                    error = context.getString(R.string.wrong_passphrase)
                                }
                            }
                        },
                        onRecoveryPhrase = { words ->
                            unlocking = true
                            error = null
                            scope.launch {
                                val done = session.unlockWithRecovery(words, client)
                                unlocking = false
                                if (done.isSuccess) {
                                    session.loadIndex(client)
                                    stage = Stage.Library
                                } else {
                                    error = context.getString(R.string.wrong_phrase)
                                }
                            }
                        },
                    )
                }

                Stage.Link -> {
                    var code by remember { mutableStateOf<String?>(null) }
                    var checking by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        if (client.hasToken()) {
                            code = runCatching { client.startLink().code }.getOrNull()
                        }
                    }
                    LinkScreen(
                        code = code,
                        busy = checking,
                        onRetry = {
                            checking = true
                            scope.launch {
                                val linked = runCatching { client.linkStatus() }.getOrDefault(false)
                                checking = false
                                if (linked) stage = Stage.Library
                            }
                        },
                        onContinue = { stage = Stage.Library },
                    )
                }

                Stage.Library -> {
                    var photos by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
                    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                    var restoring by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                    var update by remember { mutableStateOf<Updater.Update?>(null) }
                    var notice by remember { mutableStateOf<String?>(null) }
                    var permissionDenied by remember { mutableStateOf(false) }
                    var askedForPermission by remember { mutableStateOf(false) }
                    val permissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions(),
                    ) {
                        permissionDenied = missingMediaPermissions(activity).isNotEmpty()
                        photos = MediaStoreSource(activity).load()
                    }
                    // Coming back from the system settings page has to re-check, or a granted
                    // permission would keep showing the denied state.
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                permissionDenied = missingMediaPermissions(activity).isNotEmpty()
                                photos = MediaStoreSource(activity).load()
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    LaunchedEffect(Unit) {
                        update = Updater(BuildConfig.VERSION_NAME).check()
                        val missing = missingMediaPermissions(activity)
                        permissionDenied = missing.isNotEmpty()
                        // Asked once: after a refusal the screen offers the settings page instead.
                        if (missing.isNotEmpty() && !askedForPermission) {
                            askedForPermission = true
                            permissionLauncher.launch(missing.toTypedArray())
                        }
                        photos = MediaStoreSource(activity).load()
                    }
                    LibraryScreen(
                        photos = photos,
                        localBytes = photos.sumOf { it.sizeBytes },
                        cloudBytes = session.uploadedBytes,
                        cloudCount = session.index.entries.size,
                        uploadProgress = progress,
                        restoreProgress = restoring,
                        update = update,
                        notice = notice,
                        permissionDenied = permissionDenied,
                        onUpload = {
                            if (!client.hasToken()) {
                                message = context.getString(R.string.sign_in_to_upload)
                                stage = Stage.Welcome
                            } else if (progress == null) {
                                progress = 0 to photos.size
                                notice = null
                                scope.launch {
                                    session.loadIndex(client)
                                    val uploaded = session.uploadAll(photos, client) { done, total -> progress = done to total }
                                    progress = null
                                    notice = when {
                                        uploaded.isSuccess -> null
                                        uploaded.exceptionOrNull() is IndexConflictException ->
                                            context.getString(R.string.upload_conflict)
                                        else -> context.getString(R.string.upload_failed)
                                    }
                                    if (uploaded.isSuccess) {
                                        val uris = photos.map { it.uri }
                                        val sender = Deleter.deleteRequest(activity, uris)
                                        if (sender != null) {
                                            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                                            Deleter.deleteDirectly(activity, uris)
                                        }
                                    }
                                }
                            }
                        },
                        onRestore = {
                            if (restoring == null) {
                                restoring = 0 to session.index.entries.size
                                notice = null
                                scope.launch {
                                    val restored = session.restoreAll(client) { done, total -> restoring = done to total }
                                    restoring = null
                                    val total = session.index.entries.size
                                    notice = if (restored.getOrDefault(0) < total) {
                                        context.getString(R.string.restore_failed)
                                    } else {
                                        null
                                    }
                                }
                            }
                        },
                        onOpenUpdate = {
                            update?.let { info ->
                                activity.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(info.downloadUrl))
                                )
                            }
                        },
                        onOpenSettings = { stage = Stage.Settings },
                        onOpenSystemSettings = {
                            activity.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", activity.packageName, null),
                                )
                            )
                        },
                    )
                }

                Stage.Settings -> SettingsScreen(
                    version = BuildConfig.VERSION_NAME,
                    cloudCount = session.index.entries.size,
                    onSignOut = {
                        client.setToken("")
                        stage = Stage.Welcome
                    },
                    onForgetPhone = {
                        session.forgetDeviceCopy()
                        stage = Stage.Welcome
                    },
                    onBack = { stage = Stage.Library },
                )
            }
        }
    }
}

@Composable
private fun LockedBody() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = KanzColors.Text, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.vault_locked), style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.unlock_with_biometric),
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
            textAlign = TextAlign.Center,
        )
    }
}
