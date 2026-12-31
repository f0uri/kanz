package com.kanz.app.ui

import android.view.SoundEffectConstants
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView

/**
 * The tap the whole app answers with: one short system click and one light haptic, the same
 * pair the system keyboard gives, so a press is felt before the screen changes.
 */
@Composable
fun rememberTap(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(haptics, view) {
        {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            view.playSoundEffect(SoundEffectConstants.CLICK)
        }
    }
}

/**
 * The same tap, but for every button and card in the app: it is installed once as the
 * default indication, so a control cannot forget to answer a press.
 */
class TactileIndication(
    private val view: android.view.View,
    private val haptics: HapticFeedback,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TactileNode(interactionSource, view, haptics)

    override fun equals(other: Any?): Boolean = other is TactileIndication
    override fun hashCode(): Int = 31 * view.hashCode() + haptics.hashCode()
}

private class TactileNode(
    private val interactionSource: InteractionSource,
    private val view: android.view.View,
    private val haptics: HapticFeedback,
) : Modifier.Node(), DrawModifierNode {

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                if (interaction is PressInteraction.Press) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    view.playSoundEffect(SoundEffectConstants.CLICK)
                }
            }
        }
    }

    // The tap changes nothing on screen: the surface's own press scale does that.
    override fun ContentDrawScope.draw() = drawContent()
}

/** The app-wide tap, built where the view and the haptics are available. */
@Composable
fun rememberTactileIndication(): TactileIndication = TactileIndication(LocalView.current, LocalHapticFeedback.current)
