package com.kanz.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * The floating glass capsule every surface uses: a soft white wash over whatever sits behind
 * it, a hairline stroke and a lit top edge. No drop shadow, so nothing paints a grey band
 * inside the capsule.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    // 158deg in the design: the light comes from the top-left corner of the capsule.
    val wash = if (strong) {
        Brush.linearGradient(listOf(Color(0x42FFFFFF), Color(0x1AFFFFFF), Color(0x24FFFFFF)))
    } else {
        Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF), Color(0x1CFFFFFF)))
    }
    val haze = LocalHazeState.current
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (haze != null) {
                    Modifier.hazeEffect(state = haze) {
                        blurRadius = if (strong) 30.dp else 22.dp
                        noiseFactor = 0f
                        backgroundColor = Color.Transparent
                    }
                } else {
                    Modifier
                }
            )
            .background(wash)
            .border(1.dp, Color(0x4DFFFFFF), shape)
            .drawBehind {
                // The lit top edge, drawn inside the capsule so it never widens it.
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color(0x7AFFFFFF), Color(0x40FFFFFF))),
                    size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()),
                )
            },
        content = content,
    )
}

/** Press scale the whole app shares: down to 0.95 over 160ms, back on release. */
fun Modifier.kanzPress(onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "press",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(interactionSource = interaction, indication = null, onClick = onClick)
}

/** The floating navigation capsule: the droplet lights up under the tab that is active. */
@Composable
fun FloatingNav(
    active: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit = {},
    tabs: List<Pair<String, @Composable () -> Unit>>,
) {
    val tap = rememberTap()
    // The approved page marks the active tab with a lit droplet and a white label, not a
    // capsule behind it, so the droplet is the only thing that moves.
    // The capsule follows the tab that is active by reading that tab's own position, so it
    // lands on the right side in either direction without guessing the layout direction.
    var slot by remember { mutableStateOf(0f) }
    var tabWidth by remember { mutableStateOf(0f) }
    var placed by remember { mutableStateOf(false) }
    val slide = remember { Animatable(0f) }
    LaunchedEffect(slot, placed) {
        if (tabWidth == 0f) return@LaunchedEffect
        if (!placed) {
            slide.snapTo(slot)
            placed = true
        } else {
            slide.animateTo(slot, tween(durationMillis = 260, easing = FastOutSlowInEasing))
        }
    }
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp),
        radius = 31.dp,
        strong = true,
    ) {
        Box(Modifier.fillMaxSize()) {
            // The capsule is painted in the bar's own pixel space so it lands exactly on the
            // active tab in either direction, without a second layout pass.
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (tabWidth <= 0f) return@drawBehind
                        val inset = 4.dp.toPx()
                        val left = slide.value + inset
                        val top = inset
                        val w = tabWidth - inset * 2
                        val h = size.height - inset * 2
                        if (w <= 0f || h <= 0f) return@drawBehind
                        val radius = androidx.compose.ui.geometry.CornerRadius(h / 2f)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0x59FFFFFF), Color(0x24FFFFFF)),
                                startY = top,
                                endY = top + h,
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(w, h),
                            cornerRadius = radius,
                        )
                        drawRoundRect(
                            color = Color(0x4DFFFFFF),
                            topLeft = androidx.compose.ui.geometry.Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(w, h),
                            cornerRadius = radius,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    },
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, tab ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                if (index == active) {
                                    slot = coords.positionInParent().x
                                    tabWidth = coords.size.width.toFloat()
                                }
                            }
                            .kanzPress {
                                tap()
                                onSelect(index)
                            },
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        tab.second()
                        Text(
                            text = tab.first,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (index == active) KanzColors.Text else KanzColors.TextFaint,
                        )
                        // The water drop the design hangs under the active tab.
                        val lit by animateFloatAsState(
                            targetValue = if (index == active) 1f else 0f,
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                            label = "drop",
                        )
                        Box(
                            Modifier
                                .padding(top = 3.dp)
                                .graphicsLayer {
                                    alpha = lit
                                    scaleX = 0.6f + 0.4f * lit
                                    scaleY = 0.6f + 0.4f * lit
                                }
                                .size(width = 6.dp, height = 8.dp)
                                .clip(DropletShape)
                                .background(Brush.radialGradient(listOf(Color.White, Color(0xBEEFFFF0)))),
                        )
                    }
                }
            }
        }
    }
}

/** A small glass tile that carries one glyph, used as a screen mark. */
@Composable
fun GlassMark(size: Dp = 52.dp, radius: Dp = 18.dp, content: @Composable BoxScope.() -> Unit) {
    GlassSurface(modifier = Modifier.size(size), radius = radius, strong = true) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}

/** The soft bottom-heavy drop under the active navigation tab. */
private val DropletShape: androidx.compose.ui.graphics.Shape =
    androidx.compose.foundation.shape.RoundedCornerShape(
        topStartPercent = 50, topEndPercent = 50, bottomStartPercent = 50, bottomEndPercent = 50,
    )

/**
 * The glass input the design draws: a capsule, no box, the hint sitting where the text will
 * be typed. The caret is the accent so the eye finds it on a photograph.
 */
@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    masked: Boolean = false,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    singleLine: Boolean = true,
) {
    val focus = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    GlassSurface(modifier = modifier, radius = 999.dp, strong = focused) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            if (value.isEmpty()) {
                Text(hint, style = MaterialTheme.typography.titleMedium, color = KanzColors.TextFaint)
            }
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = KanzColors.Text),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(KanzColors.Accent),
                visualTransformation = if (masked) {
                    androidx.compose.ui.text.input.PasswordVisualTransformation()
                } else {
                    androidx.compose.ui.text.input.VisualTransformation.None
                },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
                interactionSource = focus,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
