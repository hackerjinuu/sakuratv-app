package tv.sakura.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Sakura UI colour tokens (docs/DESIGN.md). A near-black canvas with tonal surfaces stepping up
 * instead of outlines, one accent (red) used only for the primary action, active state and progress.
 */
object SakuraColors {
    // Canvas and tonal surfaces, lowest to highest.
    val Canvas = Color(0xFF0A0A0B)
    val Surface1 = Color(0xFF121214)
    val Surface2 = Color(0xFF18181B)
    val Surface3 = Color(0xFF202024)
    val Surface4 = Color(0xFF2A2A2F)

    // Hairlines, only where tone alone can't separate two things.
    val Hairline = Color(0x0FFFFFFF)
    val HairlineStrong = Color(0x1AFFFFFF)

    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)

    val Red = Color(0xFFE50914)
    val RedDark = Color(0xFFB20710)
    val RedSoft = Color(0x29E50914)
    val Gold = Color(0xFFFACC15)
    val Green = Color(0xFF22C55E)
    val Blue = Color(0xFF3B82F6)

    // Older names, kept so every screen moves to the new palette at once.
    val Background = Canvas
    val Surface = Surface1
    val SurfaceHigh = Surface2
    val SurfaceHighest = Surface3
    val Outline = HairlineStrong

    /** Scrim gradients over artwork: transparent at the top, canvas at the bottom. */
    val ScrimTop = Color(0x99000000)
}
