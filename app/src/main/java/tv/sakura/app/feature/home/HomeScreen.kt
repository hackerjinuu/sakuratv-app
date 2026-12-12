package tv.sakura.app.feature.home

import tv.sakura.app.ui.components.SakuraPullToRefresh
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.WatchEvent
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.core.session.SessionState
import tv.sakura.app.navigation.LocalBottomBarInset
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.LocalSnackbar
import tv.sakura.app.ui.components.Avatar
import tv.sakura.app.ui.components.EmptyState
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.PosterCard
import tv.sakura.app.ui.components.PosterCardSkeleton
import tv.sakura.app.ui.components.PosterImage
import tv.sakura.app.ui.components.SakuraButton
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.components.sharedPoster
import tv.sakura.app.ui.theme.Radius
import tv.sakura.app.ui.theme.SakuraColors
import tv.sakura.app.ui.theme.SakuraMotion
import tv.sakura.app.ui.theme.SakuraType
import tv.sakura.app.ui.theme.Space
import java.util.Locale

/** The pills under the logo: the feed, one grid per list, and My List. */
private enum class HomePill(val label: String, val tab: HomeTab?) {
    Featured("Featured", null),
    Trending("Trending", HomeTab.Trending),
    Latest("Latest", HomeTab.Latest),
    TopRated("Top Rated", HomeTab.TopRated),
    Popular("Popular", HomeTab.Popular),
    MyList("My List", null),
}

private val LeadWidth = 196.dp
private val LeadHeight = 252.dp
private val TrendWidth = 148.dp
private val TrendHeight = 222.dp
private val SmallPoster = 112.dp

/** Home: logo bar, pill tabs, then Trending Now, Continue Watching and poster rows with stars. */
@Composable
fun HomeScreen() {
    val vm = sakuraViewModel { HomeViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbar.current
    var pill by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val select: (HomePill) -> Unit = { p ->
        pill = p.ordinal
        p.tab?.let(vm::selectTab)
    }

    Column(
        Modifier
            .fillMaxSize()
            // A soft red glow behind the header, fading into the black canvas.
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(SakuraColors.Red.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.3f, 0f),
                        radius = size.width * 1.1f,
                    )
                )
            },
    ) {
        HomeHeader(session)
        PillRow(HomePill.entries[pill], onSelect = select)
        SakuraPullToRefresh(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
            val loading = state.dashboard is Load.Loading
            AnimatedContent(
                targetState = if (loading) null else HomePill.entries[pill],
                transitionSpec = {
                    (fadeIn(SakuraMotion.effects(320, 90)) + scaleIn(SakuraMotion.effects(320, 90), initialScale = 0.985f)) togetherWith
                        fadeOut(SakuraMotion.effects(120))
                },
                label = "homePill",
            ) { p ->
                when {
                    p == null -> HomeSkeleton()
                    state.dashboard is Load.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorState((state.dashboard as Load.Failed).message, onRetry = vm::retry)
                    }
                    p == HomePill.Featured -> FeaturedFeed(state, select)
                    p == HomePill.MyList -> MyListGrid(session)
                    else -> ListGrid(state.lists[p.tab] ?: TabList(), p.tab!!, vm)
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(session: SessionState) {
    val navigator = LocalNavigator.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = Space.Screen, end = Space.XS, top = Space.XS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("SakuraTV", style = SakuraType.Wordmark, color = SakuraColors.Red)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { navigator.search() }) {
            Icon(Icons.Rounded.Search, "Search", tint = SakuraColors.TextPrimary, modifier = Modifier.size(26.dp))
        }
        val user = session.user
        IconButton(onClick = { if (session.isLoggedIn) navigator.profile() else navigator.login() }) {
            if (user != null) Avatar(user.profileImage, user.username, 30.dp)
            else Icon(Icons.Outlined.AccountCircle, "Profile", tint = SakuraColors.TextPrimary, modifier = Modifier.size(28.dp))
        }
    }
}

/** Scrollable pills; the chosen one gets a red-tinted capsule with a fine red edge. */
@Composable
private fun PillRow(selected: HomePill, onSelect: (HomePill) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selected.ordinal }
        if (item == null || item.offset < 0 || item.offset + item.size > info.viewportEndOffset) {
            listState.animateScrollToItem((selected.ordinal - 1).coerceAtLeast(0))
        }
    }
    Column {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = Space.SM, vertical = Space.SM),
            horizontalArrangement = Arrangement.spacedBy(Space.XXS),
        ) {
            items(HomePill.entries, key = { it.name }) { p ->
                val on = p == selected
                val bg by animateColorAsState(if (on) SakuraColors.Red.copy(alpha = 0.18f) else Color.Transparent, SakuraMotion.effects(), label = "pillBg")
                val edge by animateColorAsState(if (on) SakuraColors.Red.copy(alpha = 0.7f) else Color.Transparent, SakuraMotion.effects(), label = "pillEdge")
                val fg by animateColorAsState(if (on) SakuraColors.TextPrimary else SakuraColors.TextSecondary, SakuraMotion.effects(), label = "pillFg")
                Text(
                    if (on) p.label.uppercase() else p.label,
                    Modifier
                        .pressable(pressedScale = 0.95f) { onSelect(p) }
                        .clip(Radius.Pill)
                        .background(bg)
                        .border(1.dp, edge, Radius.Pill)
                        .padding(horizontal = Space.MD, vertical = Space.XS),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = if (on) 0.5.sp else 0.sp,
                    color = fg,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SakuraColors.Hairline))
    }
}

@Composable
private fun FeaturedFeed(state: HomeState, select: (HomePill) -> Unit) {
    val navigator = LocalNavigator.current
    val data = state.dashboard.dataOrNull ?: return
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("home_list"),
        contentPadding = PaddingValues(top = Space.LG, bottom = LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(Space.XXL),
    ) {
        if (data.trending.isNotEmpty()) {
            item(key = "trending", contentType = "trendRow") {
                Column {
                    CapsHeader("Trending now") { select(HomePill.Trending) }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = Space.Screen),
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        verticalAlignment = Alignment.Top,
                    ) {
                        itemsIndexed(
                            data.trending.take(12),
                            key = { _, a -> "tr-${a.id}" },
                            contentType = { i, _ -> if (i == 0) "lead" else "trend" },
                        ) { i, anime ->
                            val key = "trend-${anime.id}"
                            TrendCard(anime, lead = i == 0, sharedKey = key) { navigator.anime(anime, key) }
                        }
                    }
                }
            }
        }
        if (state.continueWatching.isNotEmpty()) {
            item(key = "continue", contentType = "continueRow") {
                Column {
                    CapsHeader("Continue watching")
                    LazyRow(contentPadding = PaddingValues(horizontal = Space.Screen), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        items(state.continueWatching, key = { it.id }, contentType = { "continue" }) { event ->
                            ContinueCard(event)
                        }
                    }
                }
            }
        }
        starRow("popular", "Popular anime", data.popular) { select(HomePill.Popular) }
        starRow("latest", "Latest releases", data.latest) { select(HomePill.Latest) }
        starRow("topRated", "Top rated", data.topRated) { select(HomePill.TopRated) }
    }
}

private fun LazyListScope.starRow(key: String, title: String, list: List<Anime>, onMore: () -> Unit) {
    if (list.isEmpty()) return
    item(key = key, contentType = "starRow") {
        val navigator = LocalNavigator.current
        Column {
            CapsHeader(title, onMore)
            LazyRow(contentPadding = PaddingValues(horizontal = Space.Screen), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                items(list, key = { "$key-${it.id}" }, contentType = { "starPoster" }) { anime ->
                    val shared = "$key-${anime.id}"
                    StarPoster(anime, shared) { navigator.anime(anime, shared) }
                }
            }
        }
    }
}

/** "TRENDING NOW"-style header; tapping it (or the arrow) opens that list's grid. */
@Composable
private fun CapsHeader(title: String, onMore: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onMore != null) Modifier.pressable(pressedScale = 0.99f, onClick = onMore) else Modifier)
            .padding(start = Space.Screen, end = Space.MD, bottom = Space.SM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall, letterSpacing = 0.6.sp, modifier = Modifier.weight(1f))
        if (onMore != null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "See all", tint = SakuraColors.TextSecondary)
        }
    }
}

/** A trending poster with its details underneath; the first (lead) one is bigger and says more. */
@Composable
private fun TrendCard(anime: Anime, lead: Boolean, sharedKey: String, onClick: () -> Unit) {
    val w = if (lead) LeadWidth else TrendWidth
    Column(Modifier.width(w).testTag("anime_card").pressable(onClick = onClick)) {
        PosterImage(
            anime.imageUrl,
            Modifier.width(w).height(if (lead) LeadHeight else TrendHeight).sharedPoster(sharedKey),
            contentDescription = anime.displayTitle,
            shape = Radius.Card,
        )
        Spacer(Modifier.height(Space.XS))
        Text(
            anime.displayTitle.uppercase(),
            style = if (lead) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            anime.score?.takeIf { it > 0 }?.let {
                Icon(Icons.Rounded.Star, null, tint = SakuraColors.Gold, modifier = Modifier.size(14.dp))
                Text(String.format(Locale.US, "%.1f", it), style = SakuraType.Tabular, color = SakuraColors.Gold)
            }
            shortRating(anime.rating)?.let { RatingChip(it) }
            if (lead) shortDuration(anime.duration)?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary, maxLines = 1)
            }
        }
        if (lead && anime.genreList.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                anime.genreList.take(2).joinToString(" | "),
                style = MaterialTheme.typography.labelMedium,
                color = SakuraColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RatingChip(text: String) {
    Text(
        text,
        Modifier
            .border(1.dp, SakuraColors.TextMuted, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelSmall,
        color = SakuraColors.TextSecondary,
        maxLines = 1,
    )
}

/** "PG-13 - Teens 13 or older" → "PG-13". */
private fun shortRating(rating: String?): String? =
    rating?.substringBefore(" - ")?.trim()?.takeIf { it.isNotEmpty() && it.length <= 6 && !it.equals("None", true) }

/** "24 min. per ep." → "24m", "1 hr. 50 min." → "1h 50m". */
private fun shortDuration(d: String?): String? {
    if (d.isNullOrBlank()) return null
    val h = Regex("""(\d+)\s*hr""").find(d)?.groupValues?.get(1)
    val m = Regex("""(\d+)\s*min""").find(d)?.groupValues?.get(1)
    return listOfNotNull(h?.let { "${it}h" }, m?.let { "${it}m" }).joinToString(" ").ifEmpty { null }
}

/** Landscape artwork with the episode badge, a progress bar under it, then the title. */
@Composable
private fun ContinueCard(event: WatchEvent) {
    val navigator = LocalNavigator.current
    val anime = event.animeId ?: return
    Column(Modifier.width(236.dp).pressable { navigator.watch(anime, event.episodeNumber) }) {
        Box {
            PosterImage(anime.imageUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RoundedCornerShape(12.dp, 12.dp, 0.dp, 0.dp))
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))
                )
            )
            Text(
                "EP ${event.episodeNumber}",
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Space.XS)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                style = SakuraType.Tabular.copy(fontSize = 12.sp),
                color = Color.White,
            )
        }
        val progress = (event.progress / 100.0).toFloat().coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxWidth(progress).height(3.dp).background(SakuraColors.Red))
        }
        Spacer(Modifier.height(Space.XS))
        Text(
            anime.displayTitle.uppercase(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A small poster with its title and a five-star rating (score out of 10 → stars out of 5). */
@Composable
private fun StarPoster(anime: Anime, sharedKey: String, onClick: () -> Unit) {
    Column(Modifier.width(SmallPoster).testTag("anime_card").pressable(onClick = onClick)) {
        PosterImage(
            anime.imageUrl,
            Modifier.fillMaxWidth().aspectRatio(2f / 3f).sharedPoster(sharedKey),
            contentDescription = anime.displayTitle,
            shape = Radius.Button,
        )
        Spacer(Modifier.height(Space.XS))
        Text(anime.displayTitle, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Stars(anime.score ?: 0.0, 13.dp)
    }
}

@Composable
private fun Stars(score: Double, size: Dp) {
    val stars = (score / 2.0).toFloat()
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(5) { i ->
            val fill = (stars - i).coerceIn(0f, 1f)
            Box(Modifier.size(size)) {
                Icon(Icons.Rounded.Star, null, tint = SakuraColors.Gold.copy(alpha = 0.25f), modifier = Modifier.fillMaxSize())
                if (fill > 0f) {
                    Icon(
                        Icons.Rounded.Star, null, tint = SakuraColors.Gold,
                        modifier = Modifier.fillMaxSize().drawWithContent {
                            clipRect(right = this.size.width * fill) { this@drawWithContent.drawContent() }
                        },
                    )
                }
            }
        }
    }
}

/** One list (Trending, Latest, ...) as an endless three-column grid. */
@Composable
private fun ListGrid(list: TabList, tab: HomeTab, vm: HomeViewModel) {
    val navigator = LocalNavigator.current
    val gridState = rememberLazyGridState()
    NearEnd(gridState, tab, vm::loadMore)
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = Modifier.fillMaxSize().testTag("anime_grid"),
        contentPadding = PaddingValues(start = Space.Screen, end = Space.Screen, top = Space.LG, bottom = LocalBottomBarInset.current),
        horizontalArrangement = Arrangement.spacedBy(Space.SM),
        verticalArrangement = Arrangement.spacedBy(Space.LG),
    ) {
        items(list.items.size, key = { "${tab.name}-${list.items[it].id}" }, contentType = { "card" }) { i ->
            val anime = list.items[i]
            val shared = "grid-${tab.name}-${anime.id}"
            PosterCard(anime, onClick = { navigator.anime(anime, shared) }, sharedKey = shared)
        }
        if (list.loadingMore) {
            items(if (list.items.isEmpty()) 9 else 3, key = { "sk$it" }, contentType = { "skeleton" }) { PosterCardSkeleton() }
        }
        list.error?.let { message ->
            item(key = "err", span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(message, color = SakuraColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = vm::loadMore) { Text("Try again", color = SakuraColors.Red) }
                }
            }
        }
    }
}

@Composable
private fun NearEnd(gridState: LazyGridState, key: Any, onLoadMore: () -> Unit) {
    LaunchedEffect(gridState, key) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 6
        }.distinctUntilChanged().filter { it }.collect { onLoadMore() }
    }
}

/** The saved watchlist, or a sign-in prompt. */
@Composable
private fun MyListGrid(session: SessionState) {
    val navigator = LocalNavigator.current
    when {
        !session.isLoggedIn -> Column(
            Modifier.fillMaxSize().padding(Space.XXL),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            EmptyState(Icons.Rounded.BookmarkBorder, "Your list lives here", "Sign in to save anime and pick up where you left off.")
            Spacer(Modifier.height(Space.LG))
            SakuraButton("Sign in", navigator::login, Modifier.fillMaxWidth())
        }
        session.watchlist.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(Icons.Rounded.BookmarkBorder, "Nothing saved yet", "Tap My List on any anime to keep it here.")
        }
        else -> LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.Screen, end = Space.Screen, top = Space.LG, bottom = LocalBottomBarInset.current),
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.LG),
        ) {
            items(session.watchlist.size, key = { "my-${session.watchlist[it].id}" }) { i ->
                val anime = session.watchlist[i]
                val shared = "mylist-${anime.id}"
                PosterCard(anime, onClick = { navigator.anime(anime, shared) }, sharedKey = shared)
            }
        }
    }
}

@Composable
private fun HomeSkeleton() {
    Column(Modifier.fillMaxSize().padding(top = Space.LG), verticalArrangement = Arrangement.spacedBy(Space.XXL)) {
        Column {
            SkeletonBox(Modifier.padding(horizontal = Space.Screen).width(170.dp).height(22.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.height(Space.SM))
            Row(Modifier.padding(horizontal = Space.Screen), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Column {
                    SkeletonBox(Modifier.size(LeadWidth, LeadHeight), Radius.Card)
                    Spacer(Modifier.height(Space.XS))
                    SkeletonBox(Modifier.width(140.dp).height(16.dp), RoundedCornerShape(4.dp))
                }
                SkeletonBox(Modifier.size(TrendWidth, TrendHeight), Radius.Card)
            }
        }
        Column {
            SkeletonBox(Modifier.padding(horizontal = Space.Screen).width(150.dp).height(22.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.height(Space.SM))
            Row(Modifier.padding(horizontal = Space.Screen), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                repeat(3) { SkeletonBox(Modifier.width(SmallPoster).aspectRatio(2f / 3f), Radius.Button) }
            }
        }
    }
}
