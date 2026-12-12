package tv.sakura.app.feature.community

import tv.sakura.app.ui.components.SakuraPullToRefresh
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.Article
import tv.sakura.app.core.data.CommunityDashboard
import tv.sakura.app.core.data.Review
import tv.sakura.app.core.network.DashboardDecoder
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.core.toLoad
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.ui.components.Avatar
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.Pill
import tv.sakura.app.ui.components.PosterImage
import tv.sakura.app.ui.components.SectionHeader
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.formatDate
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.components.timeAgo
import tv.sakura.app.ui.theme.SakuraColors

@Immutable
data class CommunityState(
    val dashboard: Load<CommunityDashboard> = Load.Loading,
    val reviews: List<Review> = emptyList(),
    val refreshing: Boolean = false,
)

class CommunityViewModel(private val app: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(CommunityState())
    val state = _state.asStateFlow()
    init { load() }

    fun load(refresh: Boolean = false) = viewModelScope.launch {
        if (refresh) _state.update { it.copy(refreshing = true) }
        else if (_state.value.dashboard !is Load.Ready) _state.update { it.copy(dashboard = Load.Loading) }
        val reviews = async { apiCall { app.api.recentReviews(10).reviews } }
        val dash = apiCall { DashboardDecoder.decode(app.api.communityDashboard().string(), CommunityDashboard.serializer()) }
        _state.update { s ->
            s.copy(
                dashboard = if (dash.isFailure && s.dashboard is Load.Ready) s.dashboard else dash.toLoad(),
                reviews = reviews.await().getOrDefault(s.reviews),
                refreshing = false,
            )
        }
    }
}

@Composable
fun CommunityScreen() {
    val vm = sakuraViewModel { CommunityViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    var openArticle by remember { mutableStateOf<Article?>(null) }

    SakuraPullToRefresh(state.refreshing, onRefresh = { vm.load(refresh = true) }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "title") {
                Column(Modifier.padding(16.dp)) {
                    Text("Community", style = MaterialTheme.typography.headlineMedium)
                    Text("Anime news, reviews and what's new on SakuraTV", style = MaterialTheme.typography.bodyMedium, color = SakuraColors.TextSecondary)
                }
            }
            when (val d = state.dashboard) {
                is Load.Loading -> item(key = "loading") {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(18.dp))
                        repeat(3) { SkeletonBox(Modifier.fillMaxWidth().height(90.dp), RoundedCornerShape(14.dp)) }
                    }
                }
                is Load.Failed -> item(key = "error") { ErrorState(d.message, { vm.load() }) }
                is Load.Ready -> {
                    val data = d.data
                    data.news.mainArticle?.let { main ->
                        item(key = "featured") { FeaturedArticle(main) { openArticle = main } }
                    }
                    data.topComment?.let { top ->
                        item(key = "topComment") {
                            Column(
                                Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    .background(Brush.horizontalGradient(listOf(SakuraColors.RedDark.copy(alpha = 0.35f), SakuraColors.Surface)))
                                    .padding(16.dp),
                            ) {
                                Text("🔥 Top comment", style = MaterialTheme.typography.labelLarge, color = SakuraColors.Gold)
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(top.avatarUrl, top.user, 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(top.user, style = MaterialTheme.typography.labelLarge)
                                        Text("on ${top.article}", style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Rounded.Favorite, null, tint = SakuraColors.Red, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${top.likes}", style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("“${top.comment}”", style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (data.upcomingAnime.isNotEmpty()) {
                        item(key = "upcoming") {
                            Column {
                                SectionHeader("Coming soon", Modifier.padding(top = 6.dp))
                                LazyRow(contentPadding = PaddingValues(16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(data.upcomingAnime, key = { it.id }) { u ->
                                        Column(Modifier.width(130.dp)) {
                                            PosterImage(u.imageUrl, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                                            Spacer(Modifier.height(6.dp))
                                            Text(u.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(u.releaseDate.orEmpty(), style = MaterialTheme.typography.labelSmall, color = SakuraColors.Red)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (state.reviews.isNotEmpty()) {
                        item(key = "reviews") {
                            Column {
                                SectionHeader("Recent reviews", Modifier.padding(top = 6.dp))
                                LazyRow(contentPadding = PaddingValues(16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(state.reviews, key = { it.id }) { r -> ReviewCard(r) }
                                }
                            }
                        }
                    }
                    if (data.news.articles.isNotEmpty()) {
                        item(key = "newsHeader") { SectionHeader("Latest news", Modifier.padding(top = 6.dp, bottom = 8.dp)) }
                        items(data.news.articles, key = { "n-" + it.id }, contentType = { "article" }) { a ->
                            ArticleRow(a) { openArticle = a }
                        }
                    }
                    if (data.siteUpdates.isNotEmpty()) {
                        item(key = "updatesHeader") { SectionHeader("What's new on SakuraTV", Modifier.padding(top = 16.dp, bottom = 8.dp)) }
                        items(data.siteUpdates, key = { "u-" + it.id }) { u ->
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Pill("v${u.version.removePrefix("v")}", color = SakuraColors.Red.copy(alpha = 0.15f), textColor = SakuraColors.Red)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(u.change, style = MaterialTheme.typography.bodyMedium)
                                    Text(formatDate(u.date), style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    openArticle?.let { a -> ArticleSheet(a) { openArticle = null } }
}

@Composable
private fun FeaturedArticle(a: Article, onClick: () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 10f).pressable(pressedScale = 0.98f, onClick = onClick).clip(RoundedCornerShape(18.dp))) {
        PosterImage(a.imageUrl, Modifier.fillMaxSize(), shape = RoundedCornerShape(18.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.92f))))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            a.category?.let { Pill(it, color = SakuraColors.Red, textColor = Color.White) }
            Spacer(Modifier.height(8.dp))
            Text(a.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis, color = Color.White)
            Text("${a.authorName.orEmpty()} • ${timeAgo(a.createdAt)}", style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary)
        }
    }
}

@Composable
private fun ArticleRow(a: Article, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().pressable(pressedScale = 0.98f, onClick = onClick)
            .clip(RoundedCornerShape(14.dp)).background(SakuraColors.Surface).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterImage(a.imageUrl, Modifier.width(110.dp).aspectRatio(16f / 10f), shape = RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            a.category?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, color = SakuraColors.Red, fontWeight = FontWeight.Bold) }
            Text(a.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(timeAgo(a.createdAt), style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
        }
    }
}

@Composable
private fun ReviewCard(r: Review) {
    val navigator = LocalNavigator.current
    Column(
        Modifier.width(260.dp).pressable(pressedScale = 0.97f) { r.animeId?.let { navigator.anime(it) } }
            .clip(RoundedCornerShape(16.dp)).background(SakuraColors.Surface).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PosterImage(r.animeId?.imageUrl, Modifier.width(40.dp).aspectRatio(2f / 3f), shape = RoundedCornerShape(6.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.animeId?.displayTitle.orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Star, null, tint = SakuraColors.Gold, modifier = Modifier.size(14.dp))
                    Text(" ${r.rating}/10 • ${r.userId?.username ?: "user"}", style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(r.reviewText.orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArticleSheet(a: Article, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = SakuraColors.Surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding()) {
            PosterImage(a.imageUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(14.dp))
            a.category?.let { Pill(it, color = SakuraColors.Red, textColor = Color.White) }
            Spacer(Modifier.height(10.dp))
            Text(a.title, style = MaterialTheme.typography.headlineSmall)
            Text("${a.authorName.orEmpty()} • ${formatDate(a.createdAt)}", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary)
            Spacer(Modifier.height(14.dp))
            Text(a.summary.orEmpty(), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(24.dp))
        }
    }
}
