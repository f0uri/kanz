package com.kanz.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kanz.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** The one-time code he sends to the bot so the Worker knows which chat is his vault. */
@Composable
fun LinkScreen(code: String?, busy: Boolean, onRetry: () -> Unit, onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 26.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassSurface(modifier = Modifier.size(52.dp), radius = 18.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Send, contentDescription = null, tint = KanzColors.Text, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.link_title), style = MaterialTheme.typography.displaySmall, color = KanzColors.Text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.link_body),
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        GlassSurface(modifier = Modifier.fillMaxWidth(), radius = 22.dp, strong = true) {
            Column(Modifier.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    code ?: "••••••",
                    style = MaterialTheme.typography.displaySmall,
                    color = KanzColors.Accent,
                )
                Spacer(Modifier.height(6.dp))
                // An LTR isolate keeps the slash at the front of the command inside an RTL line.
                Text(
                    text = "\u2066/start ${code ?: "......"}\u2069",
                    style = MaterialTheme.typography.bodySmall,
                    color = KanzColors.TextFaint,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        TextButton(onClick = onRetry, enabled = !busy) {
            Text(if (busy) stringResource(R.string.link_checking) else stringResource(R.string.link_checked), color = KanzColors.Text)
        }
        TextButton(onClick = onContinue) {
            Text(stringResource(R.string.link_skip), color = KanzColors.TextFaint, style = MaterialTheme.typography.bodySmall)
        }
    }
}
