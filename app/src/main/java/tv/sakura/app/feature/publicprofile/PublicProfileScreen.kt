package tv.sakura.app.feature.publicprofile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.PublicProfileResponse
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.core.toLoad
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.PublicProfileRoute
import tv.sakura.app.ui.components.AnimeCard
import tv.sakura.app.ui.components.Avatar
import tv.sakura.app.ui.components.BackTopBar
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.SectionHeader
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.compactNumber
import tv.sakura.app.ui.components.timeAgo
import tv.sakura.app.ui.theme.SakuraColors

class PublicProfileViewModel(private val app: AppContainer, private val username: String) : ViewModel() {
    private val _state = MutableStateFlow<Load<PublicProfileResponse>>(Load.Loading)
    val state = _state.asStateFlow()
    init { load() }
    fun load() = viewModelScope.launch {
        _state.value = Load.Loading
        _state.value = apiCall { app.api.publicProfile(username) }
            .onSuccess { r -> (r.watchList + r.favoritesList).forEach(app.anime::remember) }
            .toLoad()
    }
}

@Composable
fun PublicProfileScreen(route: PublicProfileRoute) {
    val vm = sakuraViewModel(key = "user:${route.username}") { PublicProfileViewModel(it, route.username) }
    val state by vm.state.collectAsStateWithLifecycle()
    Scaffold(containerColor = SakuraColors.Background, topBar = { BackTopBar(route.username) }) { padding ->
        when (val s = state) {
            is Load.Loading -> Column(Modifier.padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SkeletonBox(Modifier.size(96.dp), CircleShape)
                Spacer(Modifier.height(12.dp))
                SkeletonBox(Modifier.width(140.dp).height(22.dp))
            }
            is Load.Failed -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { ErrorState(s.message, { vm.load() }) }
            is Load.Ready -> ProfileBody(s.data, PaddingValues(top = padding.calculateTopPadding()))
        }
    }
}

@Composable
private fun ProfileBody(data: PublicProfileResponse, padding: PaddingValues) {
    val p = data.userProfile
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp)) {
        item(key = "card") {
            Column(
                Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.verticalGradient(listOf(SakuraColors.RedDark.copy(alpha = 0.5f), SakuraColors.Surface)))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Avatar(p.avatar, p.name, 96.dp, ring = true)
                Spacer(Modifier.height(10.dp))
                Text(p.name, style = MaterialTheme.typography.headlineSmall)
                p.joined?.let { Text("Joined $it", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary) }
                Spacer(Modifier.height(10.dp))
                Text("⚡ ${compactNumber(p.power)} XP", fontWeight = FontWeight.Bold, color = SakuraColors.Gold)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    p.levels.forEachIndexed { i, level ->
                        val reached = i <= p.currentLevelIndex
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (i == p.currentLevelIndex) SakuraColors.Red.copy(alpha = 0.25f) else SakuraColors.SurfaceHighest),
                                contentAlignment = Alignment.Center,
                            ) { Text(level.icon, fontSize = 20.sp, color = if (reached) Color.Unspecified else Color.Gray.copy(alpha = 0.4f)) }
                            Text(level.value, style = MaterialTheme.typography.labelSmall, color = if (reached) Color.White else SakuraColors.TextMuted)
                        }
                    }
                }
            }
        }
        animeRow("watch", "Watchlist", data.watchList)
        animeRow("fav", "Favorites", data.favoritesList)
        if (data.activities.isNotEmpty()) {
            item(key = "actHeader") { SectionHeader("Recent activity", Modifier.padding(top = 16.dp, bottom = 8.dp)) }
            items(data.activities, key = { it.id }) { a ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SakuraColors.Surface).padding(12.dp)) {
                    Text("💬", fontSize = 16.sp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("${p.name} ${a.text}", style = MaterialTheme.typography.bodyMedium)
                        Text(timeAgo(a.time), style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.animeRow(prefix: String, title: String, list: List<Anime>) {
    if (list.isEmpty()) return
    item(key = prefix) {
        val navigator = LocalNavigator.current
        Column(Modifier.padding(top = 12.dp)) {
            SectionHeader(title)
            Spacer(Modifier.height(10.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list, key = { it.id }) { anime ->
                    val key = "pub-$prefix-${anime.id}"
                    AnimeCard(anime, onClick = { navigator.anime(anime, key) }, modifier = Modifier.width(120.dp), sharedKey = key)
                }
            }
        }
    }
}
