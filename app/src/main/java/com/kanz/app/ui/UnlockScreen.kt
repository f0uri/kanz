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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kanz.app.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Opens a vault that already exists: the passphrase first, and the 24-word phrase when the
 * passphrase is gone. Both paths end at the same master key, so a forgotten passphrase is
 * recoverable without ever asking a server for anything readable.
 */
@Composable
fun UnlockScreen(
    busy: Boolean,
    error: String?,
    onPassphrase: (CharArray) -> Unit,
    onRecoveryPhrase: (List<String>) -> Unit,
) {
    var useRecovery by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }
    var phrase by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Spacer(Modifier.weight(0.9f))
        GlassSurface(modifier = Modifier.size(46.dp), radius = 16.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = KanzColors.Text, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (useRecovery) stringResource(R.string.recovery_title) else stringResource(R.string.unlock_title_vault),
            style = MaterialTheme.typography.displaySmall,
            color = KanzColors.Text,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (useRecovery) stringResource(R.string.unlock_body_phrase) else stringResource(R.string.unlock_body_passphrase),
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
        )
        Spacer(Modifier.height(16.dp))
        if (useRecovery) {
            OutlinedTextField(
                value = phrase,
                onValueChange = { phrase = it },
                minLines = 3,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = { Text(stringResource(R.string.unlock_placeholder_words), color = KanzColors.TextFaint) },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            GlassField(
                value = passphrase,
                onValueChange = { passphrase = it },
                hint = stringResource(R.string.unlock_hint_passphrase),
                masked = true,
                keyboardType = KeyboardType.Password,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error, style = MaterialTheme.typography.bodySmall, color = KanzColors.Warning, textAlign = TextAlign.Start)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                if (useRecovery) {
                    onRecoveryPhrase(phrase.trim().split(Regex("\\s+")).filter { it.isNotBlank() })
                } else {
                    onPassphrase(passphrase.toCharArray())
                }
            },
            enabled = !busy && (if (useRecovery) phrase.isNotBlank() else passphrase.isNotBlank()),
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
            Text(if (busy) stringResource(R.string.unlock_busy) else stringResource(R.string.unlock_action), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = { useRecovery = !useRecovery }) {
            Text(
                if (useRecovery) stringResource(R.string.unlock_switch_to_passphrase) else stringResource(R.string.unlock_switch_to_recovery),
                color = KanzColors.TextFaint,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.weight(1.1f))
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = KanzColors.Text,
    unfocusedTextColor = KanzColors.Text,
    focusedBorderColor = KanzColors.GlassStroke,
    unfocusedBorderColor = KanzColors.GlassStroke,
    cursorColor = KanzColors.Accent,
)
