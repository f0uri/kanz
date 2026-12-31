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
        Text("الإعدادات", style = MaterialTheme.typography.displaySmall, color = KanzColors.Text)
        Spacer(Modifier.height(18.dp))
        GlassSurface(modifier = Modifier.fillMaxWidth(), radius = 22.dp, strong = true) {
            Column(Modifier.padding(18.dp)) {
                Text("الإصدار", style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
                Text(ltrRun(version), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                Spacer(Modifier.height(12.dp))
                Text("في الخزنة", style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
                RtlLine {
                    Text(ltrRun("$cloudCount"), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                    Text("عنصراً مشفراً", style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        TextButton(onClick = onSignOut) {
            Text("تسجيل الخروج", color = KanzColors.Text)
        }
        TextButton(onClick = onForgetPhone) {
            Text("إزالة نسخة هذا الهاتف", color = KanzColors.Warning)
        }
        Text(
            "يُحذف المفتاح من الهاتف. الصور تبقى في السحابة، وتحتاج كلمة السر أو عبارة الاسترجاع.",
            style = MaterialTheme.typography.bodySmall,
            color = KanzColors.TextFaint,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onBack) {
            Text("رجوع", color = KanzColors.Accent)
        }
        Spacer(Modifier.weight(1.1f))
    }
}
