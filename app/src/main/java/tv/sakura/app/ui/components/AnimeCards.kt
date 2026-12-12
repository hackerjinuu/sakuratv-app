package tv.sakura.app.ui.components

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Star
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import tv.sakura.app.core.data.Anime
import tv.sakura.app.ui.theme.SakuraColors

private val PosterShape = RoundedCornerShape(16.dp)

@Composable
fun PosterImage(url: String?, modifier: Modifier = Modifier, contentDescription: String? = null, shape: androidx.compose.ui.graphics.Shape = PosterShape) {
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context).data(url).memoryCacheKey(url).placeholderMemoryCacheKey(url).build(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(shape).background(SakuraColors.Surface2),
    )
}

/** Poster card used in rows and grids (now the Sakura UI [PosterCard]). */
@Composable
fun AnimeCard(
    anime: Anime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedKey: String? = null,
    subtitle: String? = null,
) = PosterCard(anime, onClick, modifier, sharedKey, subtitle)

fun metaLine(anime: Anime): String = listOfNotNull(
    anime.year?.toString(),
    anime.episodes?.takeIf { it > 0 }?.let { "$it eps" },
    anime.status?.takeIf { it.isNotBlank() },
).joinToString(" • ")

/** Wide row used by list views (search list mode, profile lists). */
@Composable
fun AnimeListItem(
    anime: Anime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedKey: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(SakuraColors.Surface1)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterImage(anime.imageUrl, Modifier.width(64.dp).aspectRatio(2f / 3f).sharedPoster(sharedKey), shape = RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(anime.displayTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(metaLine(anime), style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary, maxLines = 1)
            if (anime.genreList.isNotEmpty()) {
                Text(
                    anime.genreList.take(3).joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = SakuraColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ScoreBadge(anime.score)
        }
        trailing?.invoke()
    }
}

@Composable
fun AnimeCardSkeleton(modifier: Modifier = Modifier) = PosterCardSkeleton(modifier)

/** Grid card; kept as a name for older call sites, drawn as the Sakura UI [PosterCard]. */
@Composable
fun SiteAnimeCard(
    anime: Anime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedKey: String? = null,
) = PosterCard(anime, onClick, modifier, sharedKey)

/** "Currently Airing" / "Finished Airing" badge; green like the website. */
@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val s = status.lowercase()
    val color = when {
        "airing" in s -> Color(0xD916A34A)
        else -> Color.Black.copy(alpha = 0.55f)
    }
    Text(
        status,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        maxLines = 1,
    )
}

@Composable
fun SiteAnimeCardSkeleton(modifier: Modifier = Modifier) = PosterCardSkeleton(modifier)

/**
 * A soft, blurred version of the artwork for backdrops, at almost no cost: the image is
 * decoded at about 24×36 px and drawn scaled up, so bilinear filtering does the blurring.
 * No RenderEffect, no per-frame work.
 */
@Composable
fun BackdropImage(url: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            .size(24, 36)
            .memoryCacheKey("$url#backdrop")
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
        modifier = modifier.background(SakuraColors.Surface1),
    )
}
