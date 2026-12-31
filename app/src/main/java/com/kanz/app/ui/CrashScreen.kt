package com.kanz.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kanz.app.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Shows the previous crash so it can be copied and sent, instead of vanishing. */
@Composable
fun CrashScreen(report: String, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
    ) {
        Text(stringResource(R.string.crash_title), style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.crash_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
        )
        Spacer(Modifier.height(12.dp))
        GlassSurface(modifier = Modifier.fillMaxWidth().weight(1f), radius = 18.dp, strong = true) {
            Text(
                report,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = KanzColors.Text,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { clipboard.setText(AnnotatedString(report)) },
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = KanzColors.Ink,
                    disabledContainerColor = Color(0x59FFFFFF),
                    disabledContentColor = Color(0x990B0B0C),
                ),
            modifier = Modifier.fillMaxWidth().height(46.dp),
        ) {
            Text(stringResource(R.string.crash_copy), style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.crash_dismiss), color = KanzColors.TextFaint, style = MaterialTheme.typography.bodySmall)
        }
    }
}
