package com.kanz.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import android.os.Build
import com.kanz.app.data.Deleter
import com.kanz.app.BuildConfig
import com.kanz.app.crypto.RecoveryPhrase
import com.kanz.app.crypto.VaultCrypto
import com.kanz.app.data.MediaStoreSource
import com.kanz.app.data.Updater
import com.kanz.app.data.VaultSession
import com.kanz.app.net.WorkerClient
import kotlinx.coroutines.launch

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

@Composable
fun AppRoot() {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    val crashFile = remember { java.io.File(activity.filesDir, com.kanz.app.KanzApp.CRASH_FILE) }
    var crashReport by remember { mutableStateOf(if (crashFile.exists()) crashFile.readText() else null) }
    var stage by remember { mutableStateOf<Stage>(Stage.Locked) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val session = remember { VaultSession(activity.applicationContext) }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }
    val client = remember { WorkerClient(BuildConfig.WORKER_BASE_URL) }

    LaunchedEffect(Unit) {
        // A vault already set up on this phone opens straight to the library, offline;
        // Google sign-in is only needed for anything that talks to the Worker.
        val hasLocalVault = session.unlockFromDevice()
        if (hasLocalVault) session.loadIndexFromDisk()
        promptUnlock(
            activity = activity,
            onUnlocked = { stage = if (hasLocalVault) Stage.Library else Stage.Welcome },
            onCancelled = { stage = if (hasLocalVault) Stage.Library else Stage.Welcome },
        )
    }

    if (crashReport != null) {
        CrashScreen(
            report = crashReport.orEmpty(),
            onDismiss = {
                crashFile.delete()
                crashReport = null
            },
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF14232B), Color(0xFF0B0B0C), Color(0xFF0B0B0C))
                )
            )
    ) {
        when (stage) {
            Stage.Locked -> LockedBody()
            Stage.Passphrase -> PassphraseScreen(onContinue = { passphrase ->
                val master = VaultCrypto.newMasterKey()
                val words = RecoveryPhrase.encode(master, session.wordlist())
                stage = Stage.Recovery(passphrase, words, master)
            })
            is Stage.Recovery -> RecoveryScreen(
                words = (stage as Stage.Recovery).words,
                busy = busy,
                onDone = {
                    val recovery = stage as Stage.Recovery
                    busy = true
                    scope.launch {
                        val done = session.createVault(recovery.masterKey, recovery.passphrase, recovery.words, client)
                        busy = false
                        if (done.isSuccess) {
                            stage = Stage.Link
                        } else {
                            // The step name is kept short on screen and full in the crash report.
                            val reason = done.exceptionOrNull()?.message?.take(120)
                            message = if (reason.isNullOrBlank()) "تعذر إنشاء الخزنة" else reason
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
                                error = "كلمة السر ماشي هي. عاود."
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
                                error = "العبارة ماشي هي. عاود قراها بالترتيب."
                            }
                        }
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
                val photos = remember { MediaStoreSource(activity).load() }
                var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                var restoring by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                var update by remember { mutableStateOf<Updater.Update?>(null) }
                LaunchedEffect(Unit) {
                    update = Updater(BuildConfig.VERSION_NAME).check()
                }
                LibraryScreen(
                    photos = photos,
                    localBytes = photos.sumOf { it.sizeBytes },
                    cloudBytes = session.uploadedBytes,
                    cloudCount = session.index.entries.size,
                    uploadProgress = progress,
                    restoreProgress = restoring,
                    update = update,
                    onOpenUpdate = {
                        update?.let { info ->
                            activity.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(info.downloadUrl)))
                        }
                    },
                    onRestore = {
                        if (restoring == null) {
                            restoring = 0 to session.index.entries.size
                            scope.launch {
                                session.restoreAll(client) { done, total -> restoring = done to total }
                                restoring = null
                            }
                        }
                    },
                    onUpload = {
                        if (!client.hasToken()) {
                            message = "سجّل الدخول للرفع"
                            stage = Stage.Welcome
                        } else if (progress == null) {
                            progress = 0 to photos.size
                            scope.launch {
                                session.loadIndex(client)
                                val uploaded = session.uploadAll(photos, client) { done, total -> progress = done to total }
                                progress = null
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
                    onOpenSettings = { stage = Stage.Settings },
                )
            }
            Stage.Welcome -> WelcomeBody(
                busy = busy,
                message = message,
                onSignIn = {
                    if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) {
                        message = "إعدادات الدخول غير مكتملة"
                        return@WelcomeBody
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
                            onFailure = { message = "تعذر تسجيل الدخول" },
                        )
                    }
                },
            )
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
        Text("الخزنة مقفلة", style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            "افتح بالبصمة",
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WelcomeBody(busy: Boolean, message: String?, onSignIn: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 26.dp, end = 26.dp, top = 96.dp, bottom = 40.dp),
    ) {
        GlassSurface(modifier = Modifier.size(70.dp), radius = 24.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = KanzColors.Text, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(26.dp))
        Text(
            "صورك مشفرة ومحفوظة\nخارج الهاتف",
            style = MaterialTheme.typography.displaySmall,
            color = KanzColors.Text,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "تُشفَّر الصور على الهاتف قبل رفعها. لا يصل إلى الخادم إلا نص مشفّر.",
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
            modifier = Modifier.fillMaxWidth(0.92f),
        )
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onSignIn,
            enabled = !busy,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = KanzColors.Ink),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text("الدخول بحساب Google", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "الحساب للتعريف فقط. المفتاح يبقى معك.",
            style = MaterialTheme.typography.bodySmall,
            color = KanzColors.TextFaint,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (message != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = KanzColors.Accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
