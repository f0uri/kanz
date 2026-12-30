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
fun passphraseProblem(passphrase: String): String? {
    val trimmed = passphrase.trim()
    if (trimmed.length < 14) return "خاصها تكون طويلة: عنوان كتاب + رقم ولا كلمة زايدة"
    val parts = trimmed.split(" ").filter { it.isNotBlank() }
    if (parts.size < 2) return "زيد رقم ولا كلمة زايدة مع عنوان الكتاب"
    return null
}

@Composable
fun PassphraseScreen(onContinue: (CharArray) -> Unit) {
    var value by remember { mutableStateOf("") }
    var touched by remember { mutableStateOf(false) }
    val problem = passphraseProblem(value)
    val strength = (value.trim().length / 34f).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        GlassSurface(modifier = Modifier.size(44.dp), radius = 16.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = KanzColors.Text, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("كلمة السر ديال الخزنة", style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            "عنوان كتاب كتحفظو + رقم ولا كلمة زايدة. منها كيتولد المفتاح اللي كيشفر الصور، وما كتنعطى لحتى واحد.",
            style = MaterialTheme.typography.bodyMedium,
            color = KanzColors.TextSoft,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { value = it; touched = true },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            textStyle = MaterialTheme.typography.titleMedium,
            placeholder = { Text("مثال: الطنوبي 27", color = KanzColors.TextFaint) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = KanzColors.Text,
                unfocusedTextColor = KanzColors.Text,
                focusedBorderColor = KanzColors.GlassStroke,
                unfocusedBorderColor = KanzColors.GlassStroke,
                cursorColor = KanzColors.Accent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("القوة", style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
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
        if (touched && problem != null) {
            Spacer(Modifier.height(10.dp))
            Text(problem, style = MaterialTheme.typography.bodySmall, color = KanzColors.Warning, textAlign = TextAlign.Start)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onContinue(value.toCharArray()) },
            enabled = problem == null,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = KanzColors.Ink),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
        ) {
            Text("كمل", style = MaterialTheme.typography.titleMedium)
        }
    }
}
