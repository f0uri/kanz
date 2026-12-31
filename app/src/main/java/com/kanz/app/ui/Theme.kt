package com.kanz.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanz.app.R

/** The glass identity: one accent, small type, everything floating over a blurred photograph. */
object KanzColors {
    val Ink = Color(0xFF0B0B0C)
    val Text = Color(0xFFFFFFFF)
    val TextSoft = Color(0xCCFFFFFF)
    val TextFaint = Color(0x9EFFFFFF)
    val Accent = Color(0xFF7FE3CD)
    val GlassTop = Color(0x42FFFFFF)
    val GlassBottom = Color(0x1AFFFFFF)
    val GlassStroke = Color(0x4DFFFFFF)
    val Warning = Color(0xFFFFD9A0)
}

/** IBM Plex Sans Arabic, the four weights the design was drawn in. */
val KanzFont = FontFamily(
    Font(R.font.plex_arabic_regular, FontWeight.Normal),
    Font(R.font.plex_arabic_medium, FontWeight.Medium),
    Font(R.font.plex_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.plex_arabic_bold, FontWeight.Bold),
)

private fun style(size: Float, line: Float, weight: FontWeight) = TextStyle(
    fontFamily = KanzFont,
    fontSize = size.sp,
    lineHeight = (size * line).sp,
    fontWeight = weight,
)

private val kanzTypography = Typography(
    displayLarge = style(21f, 1.45f, FontWeight.SemiBold),
    displayMedium = style(21f, 1.45f, FontWeight.SemiBold),
    displaySmall = style(21f, 1.45f, FontWeight.SemiBold),
    headlineLarge = style(17f, 1.5f, FontWeight.SemiBold),
    headlineMedium = style(15f, 1.5f, FontWeight.SemiBold),
    headlineSmall = style(15f, 1.5f, FontWeight.SemiBold),
    titleLarge = style(15f, 1.5f, FontWeight.SemiBold),
    titleMedium = style(13f, 1.5f, FontWeight.SemiBold),
    titleSmall = style(12f, 1.6f, FontWeight.Medium),
    bodyLarge = style(12f, 1.75f, FontWeight.Normal),
    bodyMedium = style(12f, 1.75f, FontWeight.Normal),
    bodySmall = style(10f, 1.7f, FontWeight.Normal),
    labelLarge = style(13f, 1.4f, FontWeight.SemiBold),
    labelMedium = style(10.5f, 1.4f, FontWeight.Medium),
    labelSmall = style(9f, 1.4f, FontWeight.Medium),
)

/**
 * The ground every screen sits on, exactly as the design draws it: a photograph blown up and
 * blurred behind a vertical scrim, with a soft light at the top. Text stays readable on any
 * photograph because the scrim is part of the theme, not of the screen.
 */
@Composable
fun KanzGround(
    modifier: Modifier = Modifier,
    backdrop: Int = R.drawable.bg_art,
    haze: HazeState? = null,
) {
    Box(modifier.fillMaxSize()) {
        Image(
            painter = painterResource(backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.2f
                    scaleY = 1.2f
                }
                .blur(34.dp)
                .then(if (haze != null) Modifier.hazeSource(haze) else Modifier),
        )
        // brightness(.72) from the design, as a flat wash.
        Box(Modifier.fillMaxSize().background(Color(0x47000000)))
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x8C06080A),
                        0.26f to Color(0x1F06080A),
                        0.62f to Color(0x4D06080A),
                        1f to Color(0xB806080A),
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x1AFFFFFF), Color(0x00FFFFFF)),
                        center = androidx.compose.ui.geometry.Offset(0f, 0f),
                        radius = 1400f,
                    )
                )
        )
    }
}


/** Arabic text that starts with a number: the paragraph direction is forced, so the digits
 * stay at the start of the line instead of flipping to the other end. */
/** A number plus its unit or noun, isolated as one LTR run so bidi keeps it together
 * and the Arabic sentence places it where the sentence starts. */
fun ltrRun(text: String) = "\u200F\u2066" + text + "\u2069"

fun rtlParagraph(text: String) = androidx.compose.ui.text.AnnotatedString(
    text = text,
    paragraphStyle = androidx.compose.ui.text.ParagraphStyle(
        textDirection = androidx.compose.ui.text.style.TextDirection.ContentOrRtl,
    ),
)

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

@Composable
fun KanzTheme(backdrop: Int = R.drawable.bg_art, content: @Composable () -> Unit) {
    // The vault is always dark: the photograph and the glass only read on a dark ground.
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = KanzColors.Ink,
            surface = KanzColors.Ink,
            primary = KanzColors.Accent,
            onBackground = KanzColors.Text,
            onSurface = KanzColors.Text,
        ),
        typography = kanzTypography,
    ) {
        val haze = androidx.compose.runtime.remember { HazeState() }
        val tactile = rememberTactileIndication()
        Box(Modifier.fillMaxSize().background(KanzColors.Ink)) {
            KanzGround(backdrop = backdrop, haze = haze)
            CompositionLocalProvider(
                LocalHazeState provides haze,
                androidx.compose.foundation.LocalIndication provides tactile,
            ) { content() }
        }
    }
}

/**
 * A line whose parts are laid out in Arabic reading order by the layout, not by the bidi
 * algorithm: the first child sits at the right, so a number can never be pushed to the far end
 * of the line by the text engine.
 */
@Composable
fun RtlLine(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = modifier,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}
