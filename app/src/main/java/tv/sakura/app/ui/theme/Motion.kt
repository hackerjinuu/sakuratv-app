package tv.sakura.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Sakura UI motion: calm and cinematic. Spatial movement (position, size) uses critically
 * damped springs, so it is interruptible, keeps the finger's velocity and never bounces.
 * Effects (fade, colour) use a strong ease-out curve. Touch feedback is near-instant.
 */
object SakuraMotion {
    /** Fast start, long gentle landing. Never use ease-in for UI. */
    val EaseOutStrong = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

    /** Pages, shared elements, hero: settles in about half a second. */
    fun <T> spatialCalm(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 1f, stiffness = 200f, visibilityThreshold = visibilityThreshold)

    /** Sheets, expanding sections, tab indicators. */
    fun <T> spatialGentle(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = 320f, visibilityThreshold = visibilityThreshold)

    /** Fades and colour changes. */
    fun <T> effects(durationMillis: Int = 250, delayMillis: Int = 0): FiniteAnimationSpec<T> =
        tween(durationMillis, delayMillis, EaseOutStrong)

    /** Artwork and hero crossfades. */
    fun <T> effectsSlow(durationMillis: Int = 550, delayMillis: Int = 0): FiniteAnimationSpec<T> =
        tween(durationMillis, delayMillis, EaseOutStrong)

    /** Press and toggle feedback: answers in under 150 ms. */
    fun <T> feedback(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 1400f)

    /** Release after a press: a softer settle back. */
    fun <T> feedbackRelease(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 500f)

    const val HeroCrossfadeMs = 900
    const val HeroHoldMs = 7000L
    const val KenBurnsMs = 8000
    const val ImageCrossfadeMs = 450
}

/** True when the system's animator scale is 0: keep crossfades, drop drifting and autoplay. */
val LocalReduceMotion = staticCompositionLocalOf { false }
