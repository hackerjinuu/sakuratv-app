package tv.sakura.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tv.sakura.app.ui.theme.Radius
import tv.sakura.app.ui.theme.SakuraColors
import tv.sakura.app.ui.theme.SakuraMotion
import tv.sakura.app.ui.theme.SakuraType
import tv.sakura.app.ui.theme.Space

/** Long shows are split into pages of this many episodes. */
const val EPISODE_PAGE = 50

/** "1–50", "51–100"… for [episodes] (sorted); empty when one page holds them all. */
fun episodeRanges(episodes: List<Int>): List<IntRange> {
    if (episodes.size <= EPISODE_PAGE) return emptyList()
    return episodes.chunked(EPISODE_PAGE).map { it.first()..it.last() }
}

/** "24m", "1h 5m"; null when unknown. */
fun episodeLength(seconds: Int?): String? {
    val s = seconds?.takeIf { it > 0 } ?: return null
    val m = (s + 30) / 60
    return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
}

/**
 * One episode as a quiet text row: a tabular number, the title, "Episode n · 24m" and a
 * play glyph. The playing episode gets a red edge, a tint and an equalizer glyph.
 */
@Composable
fun EpisodeListRow(
    number: Int,
    title: String?,
    durationSeconds: Int?,
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** How much of it the viewer has watched (0..1), if anything. */
    progress: Float? = null,
) {
    val watched = (progress ?: 0f) >= 0.9f
    val bg by animateColorAsState(if (playing) SakuraColors.Surface1 else Color.Transparent, SakuraMotion.effects(), label = "epRowBg")
    Row(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .background(bg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(if (playing) SakuraColors.Red else Color.Transparent))
        Text(
            number.toString().padStart(2, '0'),
            style = SakuraType.Tabular.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
            color = if (playing) SakuraColors.Red else SakuraColors.TextMuted,
            modifier = Modifier.padding(start = Space.Screen - 3.dp).width(40.dp),
        )
        Column(Modifier.weight(1f).padding(end = Space.SM)) {
            Text(
                title ?: "Episode $number",
                style = MaterialTheme.typography.titleSmall,
                color = SakuraColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(
                    when {
                        playing -> "Now playing"
                        watched -> "Watched"
                        else -> "Episode $number"
                    },
                    episodeLength(durationSeconds),
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = if (playing) SakuraColors.Red.copy(alpha = 0.9f) else SakuraColors.TextMuted,
                maxLines = 1,
            )
            val p = progress ?: 0f
            if (p > 0.02f && !playing) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(0.6f).height(3.dp).clip(CircleShape).background(SakuraColors.Surface3)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).background(SakuraColors.Red))
                }
            }
        }
        Box(
            Modifier
                .padding(end = Space.Screen)
                .size(34.dp)
                .clip(CircleShape)
                .background(if (playing) SakuraColors.RedSoft else SakuraColors.Surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) Icons.Rounded.Equalizer else Icons.Rounded.PlayArrow,
                if (playing) "Playing" else "Play episode $number",
                tint = if (playing) SakuraColors.Red else SakuraColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Page chips for long shows ("1–50", "51–100"…); the selected one is filled white. */
@Composable
fun EpisodeRangeChips(ranges: List<IntRange>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (ranges.isEmpty()) return
    LazyRow(modifier, contentPadding = PaddingValues(horizontal = Space.Screen), horizontalArrangement = Arrangement.spacedBy(Space.XS)) {
        items(ranges.size, key = { it }) { i ->
            val on = i == selected
            val bg by animateColorAsState(if (on) SakuraColors.TextPrimary else SakuraColors.Surface2, SakuraMotion.effects(), label = "rangeBg")
            val fg by animateColorAsState(if (on) SakuraColors.Canvas else SakuraColors.TextSecondary, SakuraMotion.effects(), label = "rangeFg")
            val r = ranges[i]
            Text(
                "${r.first}–${r.last}",
                style = SakuraType.Tabular.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                color = fg,
                modifier = Modifier
                    .pressable(pressedScale = 0.95f) { onSelect(i) }
                    .clip(Radius.Pill)
                    .background(bg)
                    .padding(horizontal = Space.MD, vertical = 7.dp),
            )
        }
    }
}

/** A hairline between rows, inset past the number column. */
@Composable
fun RowDivider(modifier: Modifier = Modifier, start: androidx.compose.ui.unit.Dp = Space.Screen + 40.dp) {
    Box(modifier.padding(start = start, end = Space.Screen).fillMaxWidth().height(1.dp).background(SakuraColors.Hairline))
}
