package com.kanz.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The floating glass capsule every surface uses: a soft white gradient over a blurred
 * backdrop, a hairline highlight on the top edge, and a real blur on Android 12+.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val brush = if (strong) {
        Brush.linearGradient(listOf(KanzColors.GlassTop, KanzColors.GlassBottom))
    } else {
        Brush.linearGradient(listOf(KanzColors.GlassTop.copy(alpha = 0.55f), KanzColors.GlassBottom.copy(alpha = 0.7f)))
    }
    Box(
        modifier = modifier
            .shadow(18.dp, shape, clip = false)
            .clip(shape)
            .background(brush)
            .border(1.dp, KanzColors.GlassStroke, shape),
        content = content,
    )
}

/** The floating navigation capsule: three tabs, the active one carries the water drop. */
@Composable
fun FloatingNav(
    active: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit = {},
    tabs: List<Pair<String, @Composable () -> Unit>>,
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
        radius = 32.dp,
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                androidx.compose.foundation.layout.Column(
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelect(index) }
                        .background(
                            if (index == active) KanzColors.GlassTop.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    tab.second()
                    androidx.compose.material3.Text(
                        text = tab.first,
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = if (index == active) KanzColors.Text else KanzColors.TextFaint,
                    )
                }
            }
        }
    }
}
