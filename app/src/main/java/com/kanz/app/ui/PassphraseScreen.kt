package com.kanz.app.ui

import androidx.compose.foundation.background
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

/** A book title plus a number or one extra word, as he chose. Entropy comes from length. */
fun passphraseProblem(passphrase: String, context: android.content.Context): String? {
    val trimmed = passphrase.trim()
    if (trimmed.length < 14) return context.getString(com.kanz.app.R.string.passphrase_too_short)
    val parts = trimmed.split(" ").filter { it.isNotBlank() }
    if (parts.size < 2) return context.getString(com.kanz.app.R.string.passphrase_needs_extra)
    return null
}

@Composable
fun PassphraseScreen(onContinue: (CharArray) -> Unit) {
    var value by remember { mutableStateOf("") }
    var touched by remember { mutableStateOf(false) }
    val problem = passphraseProblem(value, androidx.compose.ui.platform.LocalContext.current)
    val strength = (value.trim().length / 34f).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Spacer(Modifier.weight(0.9f))
        GlassSurface(modifier = Modifier.size(44.dp), radius = 16.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = KanzColors.Text, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.passphrase_title), style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.passphrase_body),
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
        )
        Spacer(Modifier.height(16.dp))
        GlassField(
            value = value,
            onValueChange = { value = it; touched = true },
            hint = stringResource(R.string.passphrase_hint),
            masked = true,
            keyboardType = KeyboardType.Password,
            modifier = Modifier.fillMaxWidth(),
        )
        if (value.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.passphrase_strength), style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
            Text("Argon2id · 64 MiB", style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(KanzColors.GlassTop.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(strength)
                    .height(5.dp)
                    .background(KanzColors.Accent, RoundedCornerShape(3.dp))
            )
        }
        }
        if (touched && problem != null) {
            Spacer(Modifier.height(10.dp))
            Text(problem, style = MaterialTheme.typography.bodySmall, color = KanzColors.Warning, textAlign = TextAlign.Start)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onContinue(value.toCharArray()) },
            enabled = problem == null,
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
        Spacer(Modifier.weight(1.1f))
    }
}
