package tv.sakura.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing on a 4 dp grid. Screens use [Space.Screen] as their side margin. */
object Space {
    val XXS = 4.dp
    val XS = 8.dp
    val SM = 12.dp
    val MD = 16.dp
    val LG = 20.dp
    val XL = 24.dp
    val XXL = 32.dp
    val XXXL = 40.dp
    val Huge = 56.dp
    val Screen = 20.dp
}

/** Corner radii: chips 8, buttons 12, cards 16, sheets 28. */
object Radius {
    val Chip = RoundedCornerShape(8.dp)
    val Button = RoundedCornerShape(12.dp)
    val Card = RoundedCornerShape(16.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Pill = RoundedCornerShape(50)
}
