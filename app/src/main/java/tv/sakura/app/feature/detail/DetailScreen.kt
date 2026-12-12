package tv.sakura.app.feature.detail

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.sakura.app.core.LocalAppContainer
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.navigation.DetailRoute
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.LocalSnackbar
import tv.sakura.app.ui.components.BackdropImage
import tv.sakura.app.ui.components.EpisodeListRow
import tv.sakura.app.ui.components.EpisodeRangeChips
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.LocalNavAnimatedScope
import tv.sakura.app.ui.components.PosterCard
import tv.sakura.app.ui.components.PosterImage
import tv.sakura.app.ui.components.RowDivider
import tv.sakura.app.ui.components.SakuraButton
import tv.sakura.app.ui.components.SegmentedTabs
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.aboveSharedElements
import tv.sakura.app.ui.components.compactNumber
import tv.sakura.app.ui.components.episodeRanges
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.components.shareLink
import tv.sakura.app.ui.components.sharedPoster
import tv.sakura.app.ui.theme.Radius
import tv.sakura.app.ui.theme.SakuraColors
import tv.sakura.app.ui.theme.SakuraMotion
import tv.sakura.app.ui.theme.SakuraType
import tv.sakura.app.ui.theme.Space
import java.util.Locale

private val TABS = listOf("Episodes", "More Like This", "Details")

/** How far the details panel rides up over the artwork. */
private val SheetOverlap = 24.dp
private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

private data class EpisodeInfo(val number: Int, val title: String?, val seconds: Int?)

/**
 * Anime page. The tapped poster grows into the full-width artwork at the top (a shared
 * element) and the details panel slides up over its lower edge. Below the panel: an info
 * strip, then Episodes / More Like This / Details.
 */
@Composable
fun DetailScreen(route: DetailRoute) {
    val vm = sakuraViewModel(key = "detail:${route.id}") { DetailViewModel(it, route.id) }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val snackbar = LocalSnackbar.current
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val listState = rememberLazyListState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val heroHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.5f).coerceIn(340.dp, 500.dp)

    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val anime = state.anime
    // 0 at the top, 1 once the artwork has scrolled away: drives the solid top bar.
    val headerProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 600f).coerceIn(0f, 1f)
        }
    }
    val share: () -> Unit = {
        anime?.let { context.shareLink(container.siteLink("/anime-detail?id=${it.id}"), it.displayTitle) }
    }
    val requireLogin: (() -> Unit) -> Unit = { action -> if (session.isLoggedIn) action() else navigator.login() }

    Box(Modifier.fillMaxSize().background(SakuraColors.Canvas)) {
        when {
            anime == null && state.error != null -> Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
                ErrorState(state.error!!, vm::load)
            }
            anime == null -> DetailSkeleton(heroHeight)
            else -> {
                val inList = anime.id in session.watchlistIds
                val liked = anime.id in session.favoriteIds
                val episodes = remember(anime) { episodeInfo(anime) }
                val ranges = remember(episodes) { episodeRanges(episodes.map { it.number }) }
                val shown = remember(episodes, ranges, page) {
                    ranges.getOrNull(page)?.let { r -> episodes.filter { it.number in r } } ?: episodes
                }
                val related = anime.relatedByGenre.orEmpty()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.Huge)) {
                    item(key = "hero", contentType = "hero") {
                        Hero(anime, route.shared.ifEmpty { null }, heroHeight, listState::firstVisibleItemScrollOffset)
                    }
                    item(key = "sheet", contentType = "sheet") {
                        SheetTop(
                            anime = anime,
                            inList = inList,
                            liked = liked,
                            onPlay = { navigator.watch(anime) },
                            onMyList = { requireLogin(vm::toggleWatchlist) },
                            onLike = { requireLogin(vm::toggleFavorite) },
                            onShare = share,
                        )
                    }
                    item(key = "strip", contentType = "strip") {
                        InfoStrip(anime, Modifier.slideUp(delayMs = 80).padding(top = Space.XL))
                    }
                    item(key = "tabs", contentType = "tabs") {
                        SegmentedTabs(
                            TABS, tab, { tab = it },
                            Modifier.slideUp(delayMs = 120).padding(top = Space.XL, bottom = Space.XS),
                        )
                    }
                    when (tab) {
                        0 -> {
                            if (ranges.isNotEmpty()) {
                                item(key = "ranges", contentType = "ranges") {
                                    EpisodeRangeChips(ranges, page, { page = it }, Modifier.padding(vertical = Space.XS))
                                }
                            }
                            if (episodes.isEmpty()) {
                                item(key = "noEp") { Quiet(if (state.fullLoaded) "Episodes are coming soon." else "Loading episodes…") }
                            } else {
                                items(shown, key = { "ep-${it.number}" }, contentType = { "episode" }) { e ->
                                    Column(Modifier.animateItem(fadeInSpec = SakuraMotion.effects(260), placementSpec = null, fadeOutSpec = null)) {
                                        EpisodeListRow(e.number, e.title, e.seconds, playing = false, onClick = { navigator.watchEpisode(anime.id, e.number) })
                                        if (e != shown.last()) RowDivider()
                                    }
                                }
                            }
                        }
                        1 -> if (related.isEmpty()) {
                            item(key = "noRelated") { Quiet(if (state.fullLoaded) "Nothing similar yet." else "Finding similar anime…") }
                        } else {
                            items(related.chunked(3), key = { row -> "rel-" + row.joinToString { it.id } }, contentType = { "relatedRow" }) { row ->
                                Row(
                                    Modifier
                                        .animateItem(fadeInSpec = SakuraMotion.effects(260), placementSpec = null, fadeOutSpec = null)
                                        .padding(horizontal = Space.Screen, vertical = Space.XS),
                                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                                ) {
                                    row.forEach { r ->
                                        val key = "related-${anime.id}-${r.id}"
                                        PosterCard(r, { navigator.anime(r, key) }, Modifier.weight(1f), sharedKey = key)
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        else -> item(key = "details", contentType = "details") {
                            DetailsTable(anime, Modifier.animateItem(fadeInSpec = SakuraMotion.effects(260), placementSpec = null, fadeOutSpec = null))
                        }
                    }
                    if (state.error != null) item(key = "error") { ErrorState(state.error!!, vm::load) }
                }
            }
        }

        // Round glass buttons over the artwork; they gain a solid bar and the title once it scrolls away.
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawRect(SakuraColors.Canvas.copy(alpha = headerProgress * 0.96f)) }
                .statusBarsPadding()
                .padding(horizontal = Space.XS, vertical = Space.XXS),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", navigator::back)
            Text(
                anime?.displayTitle.orEmpty(),
                modifier = Modifier.weight(1f).padding(horizontal = Space.SM).graphicsLayer { alpha = headerProgress },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (anime != null) GlassIcon(Icons.Rounded.Share, "Share", share)
        }
    }
}

/**
 * Slides content up into place as the page opens (and fades it on the way out), in step with
 * the poster growing into the artwork. Outside a navigation transition it does nothing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.slideUp(delayMs: Int = 0): Modifier {
    val scope = LocalNavAnimatedScope.current ?: return this
    return with(scope) {
        this@slideUp.animateEnterExit(
            enter = slideInVertically(SakuraMotion.spatialCalm(IntOffset(1, 1))) { (it * 0.8f).toInt() } +
                fadeIn(SakuraMotion.effects(380, 60 + delayMs)),
            exit = fadeOut(SakuraMotion.effects(140)),
        )
    }
}

private fun episodeInfo(anime: Anime): List<EpisodeInfo> {
    val list = anime.episodesList.orEmpty().mapNotNull { e ->
        e.number?.let { EpisodeInfo(it, e.title?.takeIf { t -> t.isNotBlank() && t != "Unknown Title" }, e.durationSeconds) }
    }
    if (list.isNotEmpty()) return list.distinctBy { it.number }.sortedBy { it.number }
    val count = anime.episodes ?: 0
    return (1..count).map { EpisodeInfo(it, null, null) }
}

/** "PG-13 - Teens 13 or older" → "PG-13". */
private fun shortRating(rating: String?): String? =
    rating?.substringBefore(" - ")?.trim()?.takeIf { it.isNotEmpty() && it.length <= 6 && it != "None" }

private fun typeLabel(type: String?): String? = when (type?.trim()?.lowercase()) {
    null, "" -> null
    "tv" -> "TV SERIES"
    else -> type.trim().uppercase()
}

@Composable
private fun GlassIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
    ) { Icon(icon, label, tint = Color.White) }
}

/** The artwork, full width; the shared poster lands here. It drifts at half speed as you scroll. */
@Composable
private fun Hero(anime: Anime, sharedKey: String?, height: Dp, scroll: () -> Int) {
    Box(Modifier.fillMaxWidth().height(height + SheetOverlap).graphicsLayer { translationY = scroll() * 0.5f }) {
        PosterImage(
            anime.imageUrl,
            Modifier.fillMaxSize().sharedPoster(sharedKey),
            contentDescription = anime.displayTitle,
            shape = RoundedCornerShape(0.dp),
        )
        // Darken the top for the status bar and buttons, and the bottom into the panel.
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.5f),
                    0.22f to Color.Transparent,
                    0.7f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.55f),
                )
            )
        )
    }
}

/**
 * The top of the details panel. It reports a shorter height than it draws, so it overlaps the
 * artwork above by [SheetOverlap] while everything below follows on without a gap.
 */
@Composable
private fun SheetTop(
    anime: Anime,
    inList: Boolean,
    liked: Boolean,
    onPlay: () -> Unit,
    onMyList: () -> Unit,
    onLike: () -> Unit,
    onShare: () -> Unit,
) {
    Box(
        Modifier
            .layout { measurable, constraints ->
                val overlap = SheetOverlap.roundToPx()
                val p = measurable.measure(constraints)
                layout(p.width, (p.height - overlap).coerceAtLeast(0)) { p.place(0, -overlap) }
            }
            .slideUp()
            .aboveSharedElements()
            .clip(SheetShape)
            .background(SakuraColors.Canvas),
    ) {
        // The artwork's colours, softly blurred, tint the top of the panel.
        BackdropImage(anime.imageUrl, Modifier.fillMaxWidth().height(240.dp).graphicsLayer { alpha = 0.4f })
        Box(
            Modifier.fillMaxWidth().height(242.dp).background(
                Brush.verticalGradient(0f to SakuraColors.Canvas.copy(alpha = 0.3f), 1f to SakuraColors.Canvas)
            )
        )
        Column(Modifier.fillMaxWidth().padding(start = Space.Screen, end = Space.Screen, top = Space.XL)) {
            val eyebrow = listOfNotNull(typeLabel(anime.type), anime.year?.toString()).joinToString("  ·  ")
            if (eyebrow.isNotEmpty()) {
                Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = SakuraColors.Red, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(Space.XS))
            }
            Text(anime.displayTitle, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
            anime.titleJapanese?.takeIf { it.isNotBlank() && it != anime.displayTitle }?.let {
                Spacer(Modifier.height(2.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(Space.SM))
            MetaLine(anime)
            if (anime.genreList.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    anime.genreList.take(4).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = SakuraColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(Space.LG))
            SakuraButton("Play", onPlay, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow, height = 50.dp)
            anime.synopsis?.takeIf { it.isNotBlank() }?.let { text ->
                Spacer(Modifier.height(Space.LG))
                Synopsis(text)
            }
            Spacer(Modifier.height(Space.LG))
            Row(Modifier.fillMaxWidth()) {
                LabeledAction(if (inList) Icons.Rounded.Check else Icons.Rounded.Add, "My List", inList, onMyList, Modifier.weight(1f))
                LabeledAction(if (liked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder, if (liked) "Liked" else "Like", liked, onLike, Modifier.weight(1f))
                LabeledAction(Icons.Rounded.Share, "Share", false, onShare, Modifier.weight(1f))
            }
        }
    }
}

/** ★ 8.2 · 26 Episodes · Finished Airing [PG-13] */
@Composable
private fun MetaLine(anime: Anime) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val parts = listOfNotNull(
            anime.episodes?.takeIf { it > 0 }?.let { if (it == 1) "1 Episode" else "$it Episodes" },
            anime.status?.takeIf { it.isNotBlank() },
        )
        anime.score?.takeIf { it > 0 }?.let { s ->
            Icon(Icons.Rounded.Star, null, tint = SakuraColors.Gold, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(3.dp))
            Text(String.format(Locale.US, "%.1f", s), style = SakuraType.Tabular, color = SakuraColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            if (parts.isNotEmpty()) Dot()
        }
        Text(
            parts.joinToString("  ·  "),
            style = MaterialTheme.typography.bodySmall,
            color = SakuraColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        shortRating(anime.rating)?.let { r ->
            Spacer(Modifier.width(Space.XS))
            Text(
                r,
                style = MaterialTheme.typography.labelSmall,
                color = SakuraColors.TextSecondary,
                modifier = Modifier
                    .border(1.dp, SakuraColors.TextMuted.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun Dot() {
    Text("  ·  ", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextMuted)
}

/** An icon over a small label, like Netflix's My List / Rate / Share. */
@Composable
private fun LabeledAction(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint by animateColorAsState(if (active) SakuraColors.Red else SakuraColors.TextPrimary, SakuraMotion.effects(), label = "actionTint")
    Column(
        modifier.pressable(pressedScale = 0.9f, haptic = true, onClick = onClick).padding(vertical = Space.XS),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary)
    }
}

/**
 * Key facts side by side, like the App Store's info strip: a small caps label, a big value and
 * a quiet note, split by hairlines. It scrolls sideways when it doesn't fit.
 */
@Composable
private fun InfoStrip(anime: Anime, modifier: Modifier = Modifier) {
    data class Fact(val label: String, val value: String, val note: String)
    val facts = listOfNotNull(
        anime.score?.takeIf { it > 0 }?.let { Fact("SCORE", String.format(Locale.US, "%.1f", it), "out of 10") },
        anime.rank?.takeIf { it > 0 }?.let { Fact("RANKED", "#$it", "all time") },
        anime.popularity?.takeIf { it > 0 }?.let { Fact("POPULARITY", "#$it", "most watched") },
        anime.members?.takeIf { it > 0 }?.let { Fact("MEMBERS", compactNumber(it), "fans") },
        anime.studio?.takeIf { it.isNotBlank() && it != "Unknown" }?.let { Fact("STUDIO", it, "animation") },
        anime.source?.takeIf { it.isNotBlank() && it != "Unknown" }?.let { Fact("SOURCE", it, "original work") },
    )
    if (facts.isEmpty()) return
    Column(modifier) {
        Box(Modifier.padding(horizontal = Space.Screen).fillMaxWidth().height(1.dp).background(SakuraColors.Hairline))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Space.XS, vertical = Space.MD),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            facts.forEachIndexed { i, f ->
                if (i > 0) Box(Modifier.width(1.dp).height(40.dp).background(SakuraColors.Hairline))
                Column(Modifier.width(104.dp).padding(horizontal = Space.XS), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(f.label, style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted, letterSpacing = 1.sp, maxLines = 1)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        f.value,
                        style = MaterialTheme.typography.titleMedium,
                        color = SakuraColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(f.note, style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted, maxLines = 1)
                }
            }
        }
        Box(Modifier.padding(horizontal = Space.Screen).fillMaxWidth().height(1.dp).background(SakuraColors.Hairline))
    }
}

@Composable
private fun Synopsis(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val long = text.length > 200
    Text(
        buildAnnotatedString {
            if (expanded || !long) {
                append(text)
                if (long) withStyle(SpanStyle(color = SakuraColors.TextPrimary, fontWeight = FontWeight.SemiBold)) { append("  less") }
            } else {
                append(text.take(190).trimEnd().trimEnd(',', '.', ';') + "…  ")
                withStyle(SpanStyle(color = SakuraColors.TextPrimary, fontWeight = FontWeight.SemiBold)) { append("more") }
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = SakuraColors.TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 1f) { expanded = !expanded }
            .animateContentSize(SakuraMotion.spatialGentle()),
    )
}

/** Everything else as a quiet two-column table. */
@Composable
private fun DetailsTable(anime: Anime, modifier: Modifier = Modifier) {
    val rows = listOfNotNull(
        anime.titleEnglish?.takeIf { it != anime.displayTitle }?.let { "English" to it },
        anime.titleJapanese?.let { "Japanese" to it },
        anime.type?.let { "Type" to it },
        anime.episodes?.takeIf { it > 0 }?.let { "Episodes" to it.toString() },
        anime.duration?.let { "Duration" to it },
        anime.status?.let { "Status" to it },
        anime.airedString?.let { "Aired" to it },
        anime.premiered?.let { "Premiered" to it },
        anime.studio?.let { "Studio" to it },
        anime.source?.let { "Source" to it },
        anime.rating?.let { "Rating" to it },
        anime.genreList.takeIf { it.isNotEmpty() }?.let { "Genres" to it.joinToString(", ") },
    ).filter { it.second.isNotBlank() && it.second != "Unknown" }

    Column(modifier.fillMaxWidth().padding(top = Space.XS)) {
        rows.forEachIndexed { i, (label, value) ->
            Row(Modifier.padding(horizontal = Space.Screen, vertical = Space.SM)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = SakuraColors.TextMuted, modifier = Modifier.width(104.dp))
                Text(value, style = MaterialTheme.typography.bodyMedium, color = SakuraColors.TextPrimary, modifier = Modifier.weight(1f))
            }
            if (i < rows.lastIndex) RowDivider(start = Space.Screen)
        }
    }
}

@Composable
private fun Quiet(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = SakuraColors.TextMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(Space.XXL),
    )
}

@Composable
private fun DetailSkeleton(heroHeight: Dp) {
    Column(Modifier.fillMaxSize()) {
        SkeletonBox(Modifier.fillMaxWidth().height(heroHeight), RoundedCornerShape(0.dp))
        Column(Modifier.padding(Space.Screen)) {
            SkeletonBox(Modifier.width(90.dp).height(12.dp), RoundedCornerShape(4.dp))
            Spacer(Modifier.height(Space.SM))
            SkeletonBox(Modifier.width(240.dp).height(30.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.height(Space.SM))
            SkeletonBox(Modifier.width(200.dp).height(14.dp), RoundedCornerShape(4.dp))
            Spacer(Modifier.height(Space.XL))
            SkeletonBox(Modifier.fillMaxWidth().height(50.dp), Radius.Button)
        }
    }
}
