package tv.sakura.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import tv.sakura.app.ui.theme.SakuraColors

private val LocalShimmerProgress = compositionLocalOf<State<Float>?> { null }

/** One animation clock for every skeleton on screen, so they shimmer in sync and cheaply. */
@Composable
fun ShimmerHost(content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerProgress",
    )
    CompositionLocalProvider(LocalShimmerProgress provides progress, content = content)
}

private val base = SakuraColors.SurfaceHigh
private val highlight = Color(0xFF26262B)

fun Modifier.shimmer(shape: Shape = RoundedCornerShape(10.dp)): Modifier = composed {
    val progress = LocalShimmerProgress.current
    clip(shape).background(base).drawWithCache {
        val width = size.width
        onDrawBehind {
            val p = progress?.value ?: 0f
            val x = -width + p * width * 3
            drawRect(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(x, 0f),
                    end = Offset(x + width, size.height),
                )
            )
        }
    }
}

@Composable
fun SkeletonBox(modifier: Modifier, shape: Shape = RoundedCornerShape(10.dp)) {
    Box(modifier.shimmer(shape))
}
