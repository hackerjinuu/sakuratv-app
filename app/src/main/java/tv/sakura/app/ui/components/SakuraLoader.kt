package tv.sakura.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tv.sakura.app.R
import tv.sakura.app.ui.theme.SakuraColors

/** The sakura blossom from the app icon, with the icon's padding cropped away. */
@Composable
fun SakuraBlossom(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            // The blossom spans 48 of the drawable's 108 units.
            modifier = Modifier.requiredSize(size * (108f / 48f)),
        )
    }
}

/** Loading indicator: the blossom turning steadily, breathing a little as it goes. */
@Composable
fun SakuraSpinner(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val t = rememberInfiniteTransition(label = "sakuraSpin")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "turn")
    val breath by t.animateFloat(0.88f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "breath")
    SakuraBlossom(
        size,
        modifier.graphicsLayer {
            rotationZ = turn
            scaleX = breath; scaleY = breath
        },
    )
}

private val IndicatorSize = 44.dp
private val IndicatorTravel = 84.dp

/**
 * Pull-to-refresh with the blossom: it slides down and turns with your finger, then spins
 * while the refresh runs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SakuraPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = { SakuraRefreshIndicator(state, isRefreshing, Modifier.align(Alignment.TopCenter)) },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SakuraRefreshIndicator(state: PullToRefreshState, isRefreshing: Boolean, modifier: Modifier) {
    Box(
        modifier
            .graphicsLayer {
                val f = if (isRefreshing) 1f else state.distanceFraction.coerceIn(0f, 1.4f)
                translationY = (IndicatorTravel * f).toPx() - IndicatorSize.toPx()
                alpha = (f * 1.6f).coerceIn(0f, 1f)
                val s = 0.6f + 0.4f * f.coerceAtMost(1f)
                scaleX = s; scaleY = s
            }
            .size(IndicatorSize)
            .clip(CircleShape)
            .background(SakuraColors.Surface3),
        contentAlignment = Alignment.Center,
    ) {
        if (isRefreshing) {
            SakuraSpinner(size = 26.dp)
        } else {
            SakuraBlossom(26.dp, Modifier.graphicsLayer { rotationZ = state.distanceFraction * 300f })
        }
    }
}
