package com.kanz.app.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kanz.app.R
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The 24 words as a clipboard entry the system may not show on screen.
 *
 * From Android 13 the clipboard draws a preview of whatever was copied, which would put the
 * whole recovery phrase on screen in front of anyone watching or recording. The entry is marked
 * sensitive instead, so the system hides it.
 */
internal fun recoveryClip(words: List<String>, sdk: Int = Build.VERSION.SDK_INT): ClipData {
    val clip = ClipData.newPlainText("kanz", words.joinToString(" "))
    if (sdk >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    return clip
}

@Composable
fun RecoveryScreen(words: List<String>, busy: Boolean, onDone: () -> Unit) {
    var confirmed by remember { mutableStateOf(false) }
    // Set on the first tap, before any recomposition, so a fast double tap cannot start the
    // vault creation twice: two Argon2id hashes at 64 MiB each can kill the process, and a
    // process kill is not something a try/catch can catch.
    var started by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    // The words may leave the screen by an explicit copy, never by a screenshot.
    // The clipboard is emptied a minute after the copy and again when this screen closes.
    LaunchedEffect(copied) {
        if (copied) {
            delay(60_000)
            clipboard.setText(AnnotatedString(""))
            copied = false
        }
    }
    DisposableEffect(Unit) {
        onDispose { clipboard.setText(AnnotatedString("")) }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 78.dp, bottom = 30.dp),
    ) {
        Text(stringResource(R.string.recovery_title), style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.recovery_body),
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
        )
        Spacer(Modifier.height(16.dp))
        GlassSurface(modifier = Modifier.fillMaxWidth(), radius = 22.dp, strong = true) {
            Column(Modifier.padding(16.dp)) {
                // Three columns of eight, read from the right: 1 to 8 down the right
                // column, 9 to 16 down the middle, 17 to 24 down the left.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    (0 until 3).forEach { column ->
                        Column(Modifier.weight(1f)) {
                            (0 until 8).forEach { row ->
                                val position = column * 8 + row
                                val word = words.getOrNull(position) ?: return@forEach
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 5.dp),
                                ) {
                                    Text(
                                        text = ltrRun((position + 1).toString()),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KanzColors.TextFaint,
                                        modifier = Modifier.padding(end = 4.dp),
                                    )
                                    Text(
                                        word,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = KanzColors.Text,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = {
            // The platform clipboard, not the Compose helper, because only it can carry the
            // sensitive flag that keeps the phrase out of the Android 13 clipboard preview.
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            manager.setPrimaryClip(recoveryClip(words))
            copied = true
        }) {
            Text(
                if (copied) stringResource(R.string.recovery_copied) else stringResource(R.string.recovery_copy),
                style = MaterialTheme.typography.bodySmall,
                color = KanzColors.Accent,
            )
        }
        Text(
            stringResource(R.string.recovery_warning),
            style = MaterialTheme.typography.bodySmall,
            color = KanzColors.TextFaint,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { confirmed = !confirmed },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(22.dp)
                    .background(if (confirmed) KanzColors.Accent else Color.Transparent, RoundedCornerShape(7.dp))
                    .border(1.5.dp, KanzColors.GlassStroke, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (confirmed) Icon(Icons.Filled.Check, contentDescription = null, tint = KanzColors.Ink, modifier = Modifier.size(14.dp))
            }
            Text(
                stringResource(R.string.recovery_saved_on_paper),
                style = MaterialTheme.typography.bodySmall,
                color = KanzColors.TextSoft,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = {
                if (!started) {
                    started = true
                    onDone()
                }
            },
            enabled = confirmed && !busy && !started,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = KanzColors.Ink,
                    disabledContainerColor = Color(0x59FFFFFF),
                    disabledContentColor = Color(0x990B0B0C),
                ),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
        ) {
            Text(stringResource(R.string.action_continue), style = MaterialTheme.typography.titleMedium)
        }
    }
}
