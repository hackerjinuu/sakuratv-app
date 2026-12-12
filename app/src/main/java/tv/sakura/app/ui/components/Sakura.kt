package tv.sakura.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tv.sakura.app.core.data.Anime
import tv.sakura.app.ui.theme.Radius
import tv.sakura.app.ui.theme.SakuraColors
import tv.sakura.app.ui.theme.SakuraMotion
import tv.sakura.app.ui.theme.SakuraType
import tv.sakura.app.ui.theme.Space
import java.util.Locale

// ------------------------------------------------------------------ buttons

enum class ButtonKind { Primary, Secondary, Ghost }

/**
 * The one button of the app. Primary (red) is for the single main action on a screen,
 * Secondary (tonal) for the rest, Ghost (text only) for low-emphasis links.
 */
@Composable
fun SakuraButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: androidx.compose.ui.unit.Dp = 48.dp,
    shape: androidx.compose.ui.graphics.Shape = Radius.Button,
) {
    val bg = when (kind) {
        ButtonKind.Primary -> if (enabled) SakuraColors.Red else SakuraColors.Red.copy(alpha = 0.4f)
        ButtonKind.Secondary -> SakuraColors.Surface3
        ButtonKind.Ghost -> Color.Transparent
    }
    val fg = if (kind == ButtonKind.Ghost) SakuraColors.TextSecondary else Color.White
    Row(
        modifier
            .height(height)
            .pressable(enabled = enabled && !loading, haptic = kind == ButtonKind.Primary, onClick = onClick)
            .clip(shape)
            .background(bg)
            .padding(horizontal = if (kind == ButtonKind.Ghost) Space.XS else Space.LG),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), color = fg, strokeWidth = 2.dp)
        } else {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(Space.XS))
            }
            Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Netflix-style labeled icon action ("My List", "Like", "Share") with an animated icon swap. */
@Composable
fun IconAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    activeIcon: ImageVector = icon,
) {
    Column(
        modifier.pressable(pressedScale = 0.92f, haptic = true, onClick = onClick).padding(horizontal = Space.SM, vertical = Space.XS),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            active,
            transitionSpec = { (scaleIn(SakuraMotion.spatialGentle(), initialScale = 0.7f) + fadeIn(SakuraMotion.effects())) togetherWith fadeOut(SakuraMotion.effects(120)) },
            label = label,
        ) { on ->
            Icon(if (on) activeIcon else icon, null, tint = if (on) SakuraColors.Red else SakuraColors.TextPrimary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary, maxLines = 1)
    }
}

// ------------------------------------------------------------------ text bits

/** "★ 8.2 · 2019 · TV · 26 eps" in one quiet line. */
@Composable
fun MetaRow(anime: Anime, modifier: Modifier = Modifier, color: Color = SakuraColors.TextSecondary, showEpisodes: Boolean = true) {
    val parts = listOfNotNull(
        anime.year?.toString(),
        anime.type?.takeIf { it.isNotBlank() },
        anime.episodes?.takeIf { it > 0 && showEpisodes }?.let { "$it eps" },
    )
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        anime.score?.takeIf { it > 0 }?.let {
            Icon(Icons.Rounded.Star, null, tint = SakuraColors.Gold, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text(String.format(Locale.US, "%.1f", it), style = SakuraType.Tabular, color = SakuraColors.TextPrimary)
            if (parts.isNotEmpty()) Text("  ·  ", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextMuted)
        }
        Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Section title in the display face, with an optional "See all". */
@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = Space.Screen), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (action != null && onAction != null) {
            Row(
                Modifier.pressable(onClick = onAction).padding(vertical = Space.XS, horizontal = Space.XXS),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary)
                Spacer(Modifier.width(2.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = SakuraColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ------------------------------------------------------------------ cards

/** Small glass score chip used over artwork. */
@Composable
fun ScoreChip(score: Double?, modifier: Modifier = Modifier) {
    if (score == null || score <= 0) return
    Row(
        modifier.clip(Radius.Chip).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Star, null, tint = SakuraColors.Gold, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(3.dp))
        Text(String.format(Locale.US, "%.1f", score), style = SakuraType.Tabular.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize), color = Color.White)
    }
}

/**
 * The poster card for rows and grids: artwork first, no frame. Title and a quiet meta line
 * sit under the poster; the score floats on the art.
 */
@Composable
fun PosterCard(
    anime: Anime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedKey: String? = null,
    subtitle: String? = null,
    showText: Boolean = true,
) {
    Column(modifier.testTag("anime_card").pressable(onClick = onClick)) {
        Box {
            PosterImage(
                anime.imageUrl,
                Modifier.fillMaxWidth().aspectRatio(2f / 3f).sharedPoster(sharedKey),
                contentDescription = anime.displayTitle,
                shape = Radius.Card,
            )
            ScoreChip(anime.score, Modifier.align(Alignment.TopStart).padding(Space.XS))
        }
        if (showText) {
            Spacer(Modifier.height(Space.XS))
            Text(anime.displayTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle ?: listOfNotNull(anime.year?.toString(), anime.type?.takeIf { it.isNotBlank() }).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = SakuraColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PosterCardSkeleton(modifier: Modifier = Modifier, showText: Boolean = true) {
    Column(modifier) {
        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f), Radius.Card)
        if (showText) {
            Spacer(Modifier.height(Space.XS))
            SkeletonBox(Modifier.fillMaxWidth(0.85f).height(14.dp), RoundedCornerShape(4.dp))
            Spacer(Modifier.height(6.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.5f).height(11.dp), RoundedCornerShape(4.dp))
        }
    }
}

/** Continue Watching: wide art with the episode and a red progress line along the bottom. */
@Composable
fun LandscapeCard(
    imageUrl: String?,
    title: String,
    caption: String,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.pressable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(Radius.Card)) {
            PosterImage(imageUrl, Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp))
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))
                )
            )
            Box(
                Modifier.align(Alignment.Center).size(40.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(24.dp)) }
            Text(
                caption,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = Space.SM, bottom = Space.SM),
            )
            if (progress > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(SakuraColors.Red))
                }
            }
        }
        Spacer(Modifier.height(Space.XS))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Top 10: a big outlined rank number in the display face, with the poster tucked over it. */
@Composable
fun RankedCard(rank: Int, anime: Anime, onClick: () -> Unit, modifier: Modifier = Modifier, sharedKey: String? = null) {
    Box(modifier.testTag("anime_card").pressable(onClick = onClick), contentAlignment = Alignment.BottomStart) {
        // Outlined number, as on big streaming apps' Top 10 rows.
        Text(
            rank.toString(),
            style = SakuraType.Rank.copy(drawStyle = Stroke(width = 6f)),
            color = Color(0xFF52525B),
            modifier = Modifier.offset(x = (-2).dp, y = 16.dp),
        )
        PosterImage(
            anime.imageUrl,
            Modifier
                .padding(start = if (rank >= 10) 66.dp else 44.dp)
                .width(112.dp)
                .aspectRatio(2f / 3f)
                .sharedPoster(sharedKey),
            contentDescription = anime.displayTitle,
            shape = Radius.Card,
        )
    }
}

// ------------------------------------------------------------------ tabs

/**
 * Text tabs with a red underline that glides between them on a calm spring.
 * Equal-width tabs, so the indicator only needs the selected index.
 */
@Composable
fun SegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = Space.Screen)) {
        val tabWidth = maxWidth / labels.size
        val x by animateDpAsState(tabWidth * selected, SakuraMotion.spatialGentle(), label = "tab")
        Column {
            Row(Modifier.fillMaxWidth()) {
                labels.forEachIndexed { i, label ->
                    val on = i == selected
                    Box(
                        Modifier.weight(1f).pressable(pressedScale = 0.96f) { onSelect(i) }.padding(vertical = Space.SM),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (on) SakuraColors.TextPrimary else SakuraColors.TextMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(SakuraColors.Hairline)) {
                Box(
                    Modifier
                        .graphicsLayer { translationX = x.toPx() }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .padding(horizontal = Space.LG)
                        .clip(RoundedCornerShape(2.dp))
                        .background(SakuraColors.Red)
                )
            }
        }
    }
}

/** Vertical scrim helpers for text over artwork. */
val BottomScrim = Brush.verticalGradient(0f to Color.Transparent, 0.55f to SakuraColors.Canvas.copy(alpha = 0.55f), 1f to SakuraColors.Canvas)
val TopScrim = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent)
