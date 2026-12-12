package tv.sakura.app.navigation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.theme.SakuraColors
import tv.sakura.app.ui.theme.SakuraMotion

/** How much room tab screens leave at the bottom so content can scroll out from under the bar. */
val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }

/** Height of the floating bar plus its gap above the system navigation bar. */
val GlassBarHeight: Dp = 64.dp
val GlassBarGap: Dp = 10.dp

private val BarShape = RoundedCornerShape(24.dp)

/**
 * The bar's fill: near-opaque dark glass. A live blur looked similar on our black canvas but cost
 * every frame a full-screen blur pass, which mid-range phones can't afford at 60 fps.
 */
private val BarFill = SakuraColors.Surface1.copy(alpha = 0.94f)

class GlassTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

/**
 * The floating tab bar: a dark glass pill above the system bar. A soft highlight glides to the
 * selected tab on a calm spring; icons crossfade between outline and filled.
 */
@Composable
fun GlassTabBar(
    tabs: List<GlassTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    iconOverride: @Composable (index: Int, selected: Boolean) -> Boolean = { _, _ -> false },
) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = GlassBarGap)
            .height(GlassBarHeight)
            .clip(BarShape)
            .background(BarFill)
            .border(1.dp, SakuraColors.HairlineStrong, BarShape),
    ) {
        val itemWidth = maxWidth / tabs.size
        val x by animateDpAsState(itemWidth * selected.coerceAtLeast(0), SakuraMotion.spatialGentle(), label = "tabX")
        val shown by animateFloatAsState(if (selected >= 0) 1f else 0f, SakuraMotion.effects(), label = "tabShown")
        Box(
            Modifier
                .graphicsLayer {
                    translationX = x.toPx()
                    alpha = shown
                }
                .width(itemWidth)
                .fillMaxHeight()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.07f))
        )
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
            tabs.forEachIndexed { i, tab ->
                val on = i == selected
                Column(
                    Modifier.weight(1f).fillMaxHeight().pressable(pressedScale = 0.9f) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                        if (!iconOverride(i, on)) {
                            Icon(
                                if (on) tab.selectedIcon else tab.icon,
                                tab.label,
                                tint = if (on) SakuraColors.Red else SakuraColors.TextMuted,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (on) SakuraColors.TextPrimary else SakuraColors.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
