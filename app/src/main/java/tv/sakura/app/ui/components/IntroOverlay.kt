package tv.sakura.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tv.sakura.app.R
import tv.sakura.app.ui.theme.SakuraColors
import tv.sakura.app.ui.theme.SakuraMotion
import tv.sakura.app.ui.theme.SakuraType
import kotlin.math.roundToInt

private const val NAME = "SakuraTV"

/** Same color as the system splash, so the hand-off is invisible. */
private val SplashBg = Color(0xFF0B0B0B)

/** Visible size of the blossom once it settles beside the name. */
private val FlowerSize = 58.dp

/**
 * Cold-start intro, drawn over the app while it loads underneath:
 *  1. the sakura blossom (same size and spot as the system splash icon) spins a full turn and settles smaller,
 *  2. it glides left as "SakuraTV" cascades in letter by letter, and a red line sweeps beneath,
 *  3. a short hold, while the app is composed underneath, then the mark lifts slightly and fades into it.
 *
 * The app is not composed until the hold, so the motion never competes with its first frames.
 */
@Composable
fun IntroOverlay(onRevealApp: () -> Unit, onFinished: () -> Unit) {
    val reveal0 by rememberUpdatedState(onRevealApp)
    val done by rememberUpdatedState(onFinished)
    val spin = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val line = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { spin.animateTo(1f, tween(950, easing = SakuraMotion.EaseInOut)) }
            launch {
                delay(620)
                reveal.animateTo(1f, tween(760, easing = SakuraMotion.EaseOutStrong))
            }
            launch {
                delay(1150)
                line.animateTo(1f, tween(520, easing = SakuraMotion.EaseOutStrong))
            }
        }
        // Everything is still now, so this is the moment to build the app underneath: its first,
        // heaviest frame lands while nothing moves. Wait until it has been drawn, then fade out.
        reveal0()
        repeat(3) { withFrameNanos { } }
        delay(220)
        exit.animateTo(1f, tween(420, easing = SakuraMotion.EaseInOut))
        done()
    }

    // The system splash draws the 108dp-viewport icon in a 240dp box; the blossom spans 48 of those
    // units, so it first appears about 107dp wide. Start there and shrink to FlowerSize.
    val startScale = (240f * 48f / 108f) / FlowerSize.value

    Box(
        Modifier
            .fillMaxSize()
            .testTag("intro")
            .graphicsLayer { alpha = 1f - exit.value }
            .background(SplashBg)
            // Swallow touches until the intro is gone.
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            }
            // A faint red glow that blooms with the spin.
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(SakuraColors.Red.copy(alpha = 0.16f * spin.value * (1f - exit.value)), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.75f,
                    )
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val s = 1f + 0.06f * exit.value
                scaleX = s; scaleY = s
                translationY = -24.dp.toPx() * exit.value
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The blossom: the launcher artwork, with its padding cropped away.
                Box(
                    Modifier
                        .size(FlowerSize)
                        .graphicsLayer {
                            val p = spin.value
                            val s = startScale + (1f - startScale) * p
                            scaleX = s; scaleY = s
                            rotationZ = 360f * p
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.requiredSize(FlowerSize * (108f / 48f)),
                    )
                }
                // The name's slot widens from nothing, which slides the blossom left from the centre.
                Box(
                    Modifier
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val p = measurable.measure(constraints)
                            val w = (p.width * reveal.value).roundToInt()
                            layout(w, p.height) { p.place(0, 0) }
                        },
                ) {
                    Row(Modifier.padding(start = 14.dp)) {
                        NAME.forEachIndexed { i, c ->
                            Text(
                                c.toString(),
                                style = SakuraType.Wordmark.copy(fontSize = 44.sp, lineHeight = 48.sp),
                                color = SakuraColors.Red,
                                modifier = Modifier.graphicsLayer {
                                    // Each letter rises and fades in a beat after the one before.
                                    val lp = ((reveal.value * (NAME.length + 3)) - i).div(3f).coerceIn(0f, 1f)
                                    alpha = lp
                                    translationY = (1f - lp) * 18.dp.toPx()
                                    val s = 0.86f + 0.14f * lp
                                    scaleX = s; scaleY = s
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            // A thin red line that sweeps out from the centre under the mark.
            Box(
                Modifier
                    .width(180.dp)
                    .height(2.dp)
                    .drawBehind {
                        val w = size.width * line.value
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, SakuraColors.Red, Color.Transparent),
                                startX = (size.width - w) / 2f,
                                endX = (size.width + w) / 2f,
                            ),
                            topLeft = Offset((size.width - w) / 2f, 0f),
                            size = androidx.compose.ui.geometry.Size(w, size.height),
                        )
                    },
            )
        }
    }
}
