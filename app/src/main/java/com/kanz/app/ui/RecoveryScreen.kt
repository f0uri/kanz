package com.kanz.app.ui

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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun RecoveryScreen(words: List<String>, busy: Boolean, onDone: () -> Unit) {
    var confirmed by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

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
        Text("عبارة الاسترجاع", style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            "24 كلمة. بها تستعيد صورك إذا فُقد الحساب أو الهاتف.",
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
        )
        Spacer(Modifier.height(16.dp))
        GlassSurface(modifier = Modifier.fillMaxWidth(), radius = 22.dp, strong = true) {
            Column(Modifier.padding(16.dp)) {
                words.chunked(3).forEachIndexed { rowIndex, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEachIndexed { columnIndex, word ->
                            val position = rowIndex * 3 + columnIndex + 1
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    position.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KanzColors.TextFaint,
                                    modifier = Modifier.padding(end = 4.dp),
                                )
                                Text(word, style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                            }
                        }
                    }
                    Spacer(Modifier.height(11.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = {
            clipboard.setText(AnnotatedString(words.joinToString(" ")))
            copied = true
        }) {
            Text(
                if (copied) "تم النسخ · يُمسح بعد دقيقة" else "نسخ العبارة",
                style = MaterialTheme.typography.bodySmall,
                color = KanzColors.Accent,
            )
        }
        Text(
            "احفظها على ورق. لقطة الشاشة تصل إلى المعرض.",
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
                "حفظتها على ورق",
                style = MaterialTheme.typography.bodySmall,
                color = KanzColors.TextSoft,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onDone,
            enabled = confirmed && !busy,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = KanzColors.Ink),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
        ) {
            Text("متابعة", style = MaterialTheme.typography.titleMedium)
        }
    }
}
