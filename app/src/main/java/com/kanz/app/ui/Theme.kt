package com.kanz.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The glass identity: one accent, small type, everything floating over the artwork. */
object KanzColors {
    val Ink = Color(0xFF0B0B0C)
    val Text = Color(0xFFFFFFFF)
    val TextSoft = Color(0xB3FFFFFF)
    val TextFaint = Color(0x99FFFFFF)
    val Accent = Color(0xFF7FE3CD)
    val GlassTop = Color(0x42FFFFFF)
    val GlassBottom = Color(0x1AFFFFFF)
    val GlassStroke = Color(0x4DFFFFFF)
    val Warning = Color(0xFFFFD9A0)
}

private val kanzTypography = Typography(
    displaySmall = TextStyle(fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 12.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 10.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelSmall = TextStyle(fontSize = 9.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun KanzTheme(content: @Composable () -> Unit) {
    // The vault is always dark: the artwork wash and the glass only read on a dark ground.
    @Suppress("UNUSED_EXPRESSION") isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = KanzColors.Ink,
            surface = KanzColors.Ink,
            primary = KanzColors.Accent,
            onBackground = KanzColors.Text,
            onSurface = KanzColors.Text,
        ),
        typography = kanzTypography,
        content = content,
    )
}
