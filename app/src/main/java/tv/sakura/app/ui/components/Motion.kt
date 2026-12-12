package tv.sakura.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.launch
import tv.sakura.app.ui.theme.SakuraMotion
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role

/**
 * Springy, slightly-shrinking press feedback used on every tappable card and button.
 *
 * It is a node-based [androidx.compose.foundation.IndicationNodeFactory] on a plain
 * `clickable`, so a list of cards costs no extra composition or state per item: the
 * scale node is only created when a finger first touches the item, and the animation
 * only redraws (no recomposition, no layout).
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    role: Role = Role.Button,
    haptic: Boolean = false,
    onClick: () -> Unit,
): Modifier =
    if (haptic) hapticPressable(enabled, pressedScale, role, onClick)
    else clickable(interactionSource = null, indication = PressScale(pressedScale), enabled = enabled, role = role, onClick = onClick)

private fun Modifier.hapticPressable(enabled: Boolean, pressedScale: Float, role: Role, onClick: () -> Unit): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    clickable(interactionSource = null, indication = PressScale(pressedScale), enabled = enabled, role = role) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
}

private data class PressScale(val pressedScale: Float) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressScaleNode(interactionSource, pressedScale)
}

private class PressScaleNode(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
) : Modifier.Node(), DrawModifierNode {
    private val scale = Animatable(1f)

    override fun onAttach() {
        if (pressedScale == 1f) return
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> launch { scale.animateTo(pressedScale, SakuraMotion.feedback()) }
                    is PressInteraction.Release, is PressInteraction.Cancel ->
                        launch { scale.animateTo(1f, SakuraMotion.feedbackRelease()) }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val s = scale.value
        if (s == 1f) drawContent() else scale(s) { this@draw.drawContent() }
    }
}


@Composable
fun rememberHaptics() = LocalHapticFeedback.current
