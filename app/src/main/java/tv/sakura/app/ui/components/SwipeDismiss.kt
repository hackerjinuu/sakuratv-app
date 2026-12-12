package tv.sakura.app.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import tv.sakura.app.ui.theme.SakuraMotion

/**
 * Pull a page down from the top of its list to close it, like a card. The page follows the
 * finger (at half speed), shrinks a little and rounds its corners; past the threshold a
 * haptic tick says letting go will close it. Short pulls spring back.
 */
@Composable
fun SwipeDownToDismiss(onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val threshold = with(density) { 132.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    var drag by remember { mutableFloatStateOf(0f) }
    var armed by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }

    fun setDrag(value: Float) {
        drag = value
        val nowArmed = value > threshold
        if (nowArmed != armed) {
            armed = nowArmed
            if (nowArmed) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Pushing back up while pulled: shrink the pull before the list scrolls.
                if (leaving || drag <= 0f || available.y >= 0f) return Offset.Zero
                val next = (drag + available.y).coerceAtLeast(0f)
                val used = next - drag
                setDrag(next)
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // The list is at its top and the finger keeps pulling down.
                if (leaving || source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                setDrag(drag + available.y * 0.5f)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag <= 0f) return Velocity.Zero
                if (drag > threshold || (available.y > 2400f && drag > threshold / 3)) {
                    leaving = true
                    dismiss()
                } else {
                    scope.launch { animate(drag, 0f, animationSpec = SakuraMotion.spatialGentle()) { v, _ -> setDrag(v) } }
                }
                return available
            }
        }
    }

    Box(
        modifier
            .nestedScroll(connection)
            .graphicsLayer {
                if (drag > 0f) {
                    val f = (drag / size.height).coerceIn(0f, 1f)
                    translationY = drag
                    scaleX = 1f - f * 0.18f
                    scaleY = 1f - f * 0.18f
                    shape = RoundedCornerShape((28 * f * 3).coerceAtMost(28f).dp)
                    clip = true
                }
            },
    ) { content() }
}
