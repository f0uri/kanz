package com.kanz.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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

@Composable
fun SettingsScreen(
    version: String,
    cloudCount: Int,
    onSignOut: () -> Unit,
    onForgetPhone: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.85f))
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(18.dp))
        GlassSurface(modifier = Modifier.fillMaxWidth(), radius = 22.dp, strong = true) {
            Column(Modifier.padding(18.dp)) {
                Text(stringResource(R.string.settings_version), style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
                Text(ltrRun(version), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.settings_in_vault), style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
                RtlLine {
                    Text(ltrRun("$cloudCount"), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                    Text(stringResource(R.string.settings_items_encrypted), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        TextButton(onClick = onSignOut) {
            Text(stringResource(R.string.settings_sign_out), color = KanzColors.Text)
        }
        TextButton(onClick = onForgetPhone) {
            Text(stringResource(R.string.settings_forget_phone), color = KanzColors.Warning)
        }
        Text(
            stringResource(R.string.settings_forget_body),
            style = MaterialTheme.typography.bodySmall,
            color = KanzColors.TextFaint,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.action_back), color = KanzColors.Accent)
        }
        Spacer(Modifier.weight(1.1f))
    }
}
