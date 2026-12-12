package tv.sakura.app.ui.components

import androidx.compose.animation.core.VisibilityThreshold

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

private val posterBounds = BoundsTransform { _: Rect, _: Rect ->
    tv.sakura.app.ui.theme.SakuraMotion.spatialCalm(Rect.VisibilityThreshold)
}

/**
 * The poster flies from the card into the detail screen (and back). Keys include
 * where the card was shown, because the same anime can sit in several rows.
 */
@Composable
fun Modifier.sharedPoster(key: String?): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalNavAnimatedScope.current ?: return this
    if (key == null) return this
    return with(shared) {
        this@sharedPoster.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animated,
            boundsTransform = posterBounds,
        )
    }
}

/**
 * Keeps this content drawn above posters that are mid-flight, e.g. a panel that overlaps the
 * artwork a poster is growing into, so its edge doesn't pop in when the flight ends.
 */
@Composable
fun Modifier.aboveSharedElements(): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    return with(shared) { this@aboveSharedElements.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 1f) }
}
