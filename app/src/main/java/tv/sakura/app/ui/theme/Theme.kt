package tv.sakura.app.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

private val colors = darkColorScheme(
    primary = SakuraColors.Red,
    onPrimary = Color.White,
    primaryContainer = SakuraColors.RedDark,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFF87171),
    onSecondary = Color.White,
    secondaryContainer = SakuraColors.RedSoft,
    onSecondaryContainer = Color(0xFFFFDAD7),
    tertiary = SakuraColors.Gold,
    background = SakuraColors.Canvas,
    onBackground = SakuraColors.TextPrimary,
    surface = SakuraColors.Canvas,
    onSurface = SakuraColors.TextPrimary,
    surfaceVariant = SakuraColors.Surface3,
    onSurfaceVariant = SakuraColors.TextSecondary,
    surfaceContainerLowest = SakuraColors.Canvas,
    surfaceContainerLow = SakuraColors.Surface1,
    surfaceContainer = SakuraColors.Surface2,
    surfaceContainerHigh = SakuraColors.Surface3,
    surfaceContainerHighest = SakuraColors.Surface4,
    surfaceBright = SakuraColors.Surface4,
    surfaceDim = SakuraColors.Canvas,
    outline = SakuraColors.HairlineStrong,
    outlineVariant = SakuraColors.Hairline,
    error = Color(0xFFF87171),
    onError = Color.Black,
    inverseSurface = SakuraColors.TextPrimary,
    inverseOnSurface = SakuraColors.Canvas,
    scrim = Color.Black,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SakuraTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = colors, typography = SakuraTypography, shapes = shapes, content = content)
    }
}

val TextStyle.muted: TextStyle get() = copy(color = SakuraColors.TextSecondary)
