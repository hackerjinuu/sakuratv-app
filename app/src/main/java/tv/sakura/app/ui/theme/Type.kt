package tv.sakura.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import tv.sakura.app.R

/** SakuraTV's own drawn display face (tools/font/build_display_font.py): logo, titles, headers. */
val SakuraDisplay = FontFamily(
    Font(R.font.sakura_display_semibold, FontWeight.SemiBold),
    Font(R.font.sakura_display_bold, FontWeight.Bold),
)

/** Body text: Geist (SIL Open Font License, assets/licenses/Geist-OFL.txt). */
val SakuraBody = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
    Font(R.font.geist_bold, FontWeight.Bold),
)

private fun display(size: Int, line: Int, weight: FontWeight = FontWeight.Bold, tracking: Double = 0.0) = TextStyle(
    fontFamily = SakuraDisplay, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em,
)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) = TextStyle(
    fontFamily = SakuraBody, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em,
)

/**
 * One type scale for the whole app. Display slots use Sakura Display; everything people read
 * in sentences uses Geist. Scale: display 34/40, headline 26/32, title 20/26, body 15/22,
 * label 13/18, caption 11/14.
 */
val SakuraTypography = Typography(
    displayLarge = display(48, 52, tracking = -0.01),
    displayMedium = display(40, 46, tracking = -0.01),
    displaySmall = display(34, 40),
    headlineLarge = display(30, 36),
    headlineMedium = display(26, 32),
    headlineSmall = display(22, 28),
    titleLarge = body(20, 26, FontWeight.SemiBold, -0.01),
    titleMedium = body(16, 22, FontWeight.SemiBold),
    titleSmall = body(14, 20, FontWeight.Medium),
    bodyLarge = body(16, 24),
    bodyMedium = body(15, 22),
    bodySmall = body(13, 18),
    labelLarge = body(14, 20, FontWeight.SemiBold),
    labelMedium = body(13, 18, FontWeight.Medium),
    labelSmall = body(11, 14, FontWeight.Medium, 0.02),
)

object SakuraType {
    /** The "SakuraTV" wordmark. */
    val Wordmark = display(26, 30, tracking = -0.01)

    /** Big ranking numbers on Top 10 cards. */
    val Rank = display(96, 96)

    /** Numbers that line up in columns (scores, episode counts, timers). */
    val Tabular = body(13, 18, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum")
}
