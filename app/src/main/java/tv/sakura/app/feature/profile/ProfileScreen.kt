package tv.sakura.app.feature.profile

import tv.sakura.app.ui.components.SakuraPullToRefresh
import tv.sakura.app.ui.components.SakuraButton
import tv.sakura.app.ui.components.ButtonKind
import tv.sakura.app.ui.theme.Radius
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.FullProfile
import tv.sakura.app.core.data.Milestone
import tv.sakura.app.core.data.User
import tv.sakura.app.core.data.WatchEvent
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.core.session.SessionState
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.LocalSnackbar
import tv.sakura.app.ui.components.AnimeCard
import tv.sakura.app.ui.components.Avatar
import tv.sakura.app.ui.components.EmptyState
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.Pill
import tv.sakura.app.ui.components.PosterImage
import tv.sakura.app.ui.components.PrimaryButton
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.compactNumber
import tv.sakura.app.ui.components.formatDate
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.components.timeAgo
import tv.sakura.app.ui.theme.SakuraColors

private enum class ProfileTab(val label: String) { Watchlist("Watchlist"), Favorites("Favorites"), History("History"), Rewards("Rewards"), Activity("Activity") }

@Composable
fun ProfileScreen() {
    val vm = sakuraViewModel { ProfileViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbar.current
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    if (!session.isLoggedIn) {
        LoggedOut()
        return
    }
    SakuraPullToRefresh(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
        ProfileContent(state, session, vm)
    }
}

@Composable
private fun LoggedOut() {
    val navigator = LocalNavigator.current
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to SakuraColors.Red.copy(alpha = 0.25f), 0.55f to SakuraColors.Background))
            .statusBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🌸", fontSize = 64.sp)
        Spacer(Modifier.height(16.dp))
        Text("Your anime, everywhere", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Log in to keep a watchlist and favorites, continue where you left off, comment, vote and earn badges.",
            style = MaterialTheme.typography.bodyLarge,
            color = SakuraColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton("Log in", onClick = navigator::login, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        SakuraButton("Create an account", navigator::register, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, height = 50.dp)
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = navigator::help) { Text("Help & support", color = SakuraColors.TextSecondary) }
    }
}

@Composable
private fun ProfileContent(state: ProfileState, session: SessionState, vm: ProfileViewModel) {
    val navigator = LocalNavigator.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val profile = state.profile.dataOrNull
    val user = session.user ?: User()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "header", contentType = "header") {
            ProfileHeader(user, onLogout = { vm.logout { navigator.tab(tv.sakura.app.navigation.HomeRoute) } })
        }
        if (!user.emailVerified && profile != null && !profile.profile.isEmailVerified) {
            item(key = "verify") {
                Row(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .pressable(pressedScale = 0.98f, onClick = navigator::security)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SakuraColors.Gold.copy(alpha = 0.12f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.MarkEmailUnread, null, tint = SakuraColors.Gold)
                    Spacer(Modifier.width(10.dp))
                    Text("Verify your email to comment and review. Tap to resend the link.", style = MaterialTheme.typography.bodySmall, color = SakuraColors.Gold)
                }
            }
        }
        when (val p = state.profile) {
            is Load.Loading -> item(key = "loading") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeletonBox(Modifier.fillMaxWidth().height(110.dp), RoundedCornerShape(16.dp))
                    SkeletonBox(Modifier.fillMaxWidth().height(80.dp), RoundedCornerShape(16.dp))
                }
            }
            is Load.Failed -> item(key = "error") { ErrorState(p.message, onRetry = { vm.load() }) }
            is Load.Ready -> {
                item(key = "level", contentType = "level") { LevelCard(p.data) }
                item(key = "stats", contentType = "stats") { StatsRow(p.data, session.watchlist.size) }
            }
        }
        item(key = "tabs", contentType = "tabs") {
            PrimaryScrollableTabRow(
                selectedTabIndex = tab,
                containerColor = SakuraColors.Background,
                edgePadding = 16.dp,
                divider = {},
                indicator = {
                    TabRowDefaults.PrimaryIndicator(Modifier.tabIndicatorOffset(tab, matchContentSize = true), color = SakuraColors.Red, width = 28.dp)
                },
            ) {
                ProfileTab.entries.forEachIndexed { i, t ->
                    Tab(
                        selected = tab == i,
                        onClick = { tab = i },
                        text = { Text(t.label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) },
                        selectedContentColor = Color.White,
                        unselectedContentColor = SakuraColors.TextSecondary,
                    )
                }
            }
        }
        when (ProfileTab.entries[tab]) {
            ProfileTab.Watchlist -> animeGrid("wl", session.watchlist, Icons.Outlined.BookmarkBorder, "Your watchlist is empty", "Tap the bookmark on any anime to save it for later.") { vm.remove(it, watchlist = true) }
            ProfileTab.Favorites -> animeGrid("fav", session.favorites, Icons.Outlined.FavoriteBorder, "No favorites yet", "Tap the heart on an anime you love.") { vm.remove(it, watchlist = false) }
            ProfileTab.History -> historyList(state.history)
            ProfileTab.Rewards -> if (profile != null) rewards(profile, state.claiming, vm::claim, vm::setTag)
            ProfileTab.Activity -> activity(profile)
        }
    }
}

@Composable
private fun ProfileHeader(user: User, onLogout: () -> Unit) {
    val navigator = LocalNavigator.current
    var menu by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .background(Brush.linearGradient(listOf(SakuraColors.RedDark, Color(0xFF4C0519), SakuraColors.Background)))
        )
        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(4.dp)) {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = SakuraColors.SurfaceHigh) {
                MenuRow("Edit profile", Icons.Outlined.Edit) { menu = false; navigator.editProfile() }
                MenuRow("Account & security", Icons.Outlined.Security) { menu = false; navigator.security() }
                MenuRow("Help & support", Icons.AutoMirrored.Outlined.HelpOutline) { menu = false; navigator.help() }
                MenuRow("Log out", Icons.AutoMirrored.Outlined.Logout) { menu = false; onLogout() }
            }
        }
        Column(Modifier.padding(top = 100.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(user.profileImage, user.username, 96.dp, Modifier.pressable(onClick = navigator::editProfile), ring = true)
            Spacer(Modifier.height(10.dp))
            Text(user.username, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                user.nameTag?.let { Pill(it, color = SakuraColors.Gold.copy(alpha = 0.15f), textColor = SakuraColors.Gold) }
                if (user.createdAt != null) {
                    Text("Joined ${formatDate(user.createdAt, "MMM yyyy")}", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick, leadingIcon = { Icon(icon, null) })
}

@Composable
private fun LevelCard(p: FullProfile) {
    val xp = p.profile.xp
    val milestones = p.milestoneData.milestones.sortedBy { it.threshold }
    val next = milestones.firstOrNull { it.threshold > xp }
    val current = milestones.lastOrNull { it.threshold <= xp }
    val progress = if (next == null) 1f else {
        val from = current?.threshold ?: 0
        ((xp - from).toFloat() / (next.threshold - from).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    Column(
        Modifier
            .padding(16.dp)
            .fillMaxWidth()
            .clip(Radius.Card)
            .background(SakuraColors.Surface1)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(current?.icon ?: "🌟", fontSize = 30.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Level ${p.profile.level} • ${current?.name ?: "New"}", style = MaterialTheme.typography.titleMedium)
                Text("${compactNumber(xp)} XP", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = SakuraColors.Red,
            trackColor = SakuraColors.SurfaceHighest,
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (next != null) "${next.threshold - xp} XP to ${next.icon} ${next.name}" else "Max milestone reached!",
            style = MaterialTheme.typography.labelMedium,
            color = SakuraColors.TextSecondary,
        )
    }
}

@Composable
private fun StatsRow(p: FullProfile, watchlistSize: Int) {
    val hours = p.profile.stats.totalMinutes / 60
    Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("${hours}h", "Watched", Modifier.weight(1f))
        Stat("${p.profile.stats.totalEpisodes}", "Episodes", Modifier.weight(1f))
        Stat("${p.profile.totalComments + p.profile.totalReplies}", "Comments", Modifier.weight(1f))
        Stat("$watchlistSize", "Saved", Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(SakuraColors.Surface).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.animeGrid(
    prefix: String,
    list: List<Anime>,
    icon: ImageVector,
    emptyTitle: String,
    emptyMessage: String,
    onRemove: (Anime) -> Unit,
) {
    if (list.isEmpty()) {
        item(key = "$prefix-empty") { EmptyState(icon, emptyTitle, emptyMessage, Modifier.animateItem()) }
        return
    }
    items(list.chunked(3), key = { row -> "$prefix-" + row.joinToString { it.id } }, contentType = { "gridRow" }) { row ->
        val navigator = LocalNavigator.current
        Row(Modifier.animateItem().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { anime ->
                Box(Modifier.weight(1f)) {
                    val key = "$prefix-${anime.id}"
                    AnimeCard(anime, onClick = { navigator.anime(anime, key) }, sharedKey = key)
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 30.dp, end = 4.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .pressable(pressedScale = 0.85f) { onRemove(anime) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, "Remove", tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.historyList(history: List<WatchEvent>) {
    if (history.isEmpty()) {
        item(key = "history-empty") { EmptyState(Icons.Outlined.History, "Nothing watched yet", "Episodes you open show up here.", Modifier.animateItem()) }
        return
    }
    items(history, key = { "h-" + it.id }, contentType = { "history" }) { event ->
        val navigator = LocalNavigator.current
        val anime = event.animeId ?: return@items
        Row(
            Modifier
                .animateItem()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .pressable(pressedScale = 0.98f) { navigator.watch(anime, event.episodeNumber) }
                .clip(RoundedCornerShape(14.dp))
                .background(SakuraColors.Surface)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                PosterImage(anime.imageUrl, Modifier.width(110.dp).aspectRatio(16f / 9f), shape = RoundedCornerShape(10.dp))
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(anime.displayTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Episode ${event.episodeNumber} • ${timeAgo(event.updatedAt)}", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary)
                if (event.progress > 0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (event.progress / 100).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = SakuraColors.Red,
                        trackColor = SakuraColors.SurfaceHighest,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.rewards(
    profile: FullProfile,
    claiming: String?,
    onClaim: (String) -> Unit,
    onSetTag: (String) -> Unit,
) {
    val p = profile.profile
    items(profile.milestoneData.milestones, key = { "m-" + it.name }, contentType = { "milestone" }) { m: Milestone ->
        val earned = m.name in p.badges || m.threshold == 0
        val claimable = m.name in p.claimableBadges
        val activeTag = p.nameTag == m.tag
        Row(
            Modifier
                .animateItem()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (claimable) SakuraColors.Gold.copy(alpha = 0.1f) else SakuraColors.Surface)
                .border(1.dp, if (claimable) SakuraColors.Gold else SakuraColors.Outline, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(SakuraColors.SurfaceHighest),
                contentAlignment = Alignment.Center,
            ) {
                if (earned || claimable) Text(m.icon, fontSize = 24.sp)
                else Icon(Icons.Rounded.Lock, null, tint = SakuraColors.TextMuted)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(m.name, style = MaterialTheme.typography.titleSmall)
                Text("${m.requirement} • tag “${m.tag}”", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary)
            }
            when {
                claimable -> PrimaryButton("Claim", onClick = { onClaim(m.name) }, loading = claiming == m.name, modifier = Modifier.height(40.dp))
                earned && activeTag -> Pill("In use", color = SakuraColors.Green.copy(alpha = 0.15f), textColor = SakuraColors.Green)
                earned -> TextButton(onClick = { onSetTag(m.name) }) { Text("Use tag", color = SakuraColors.Red) }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.activity(profile: FullProfile?) {
    val list = profile?.activity.orEmpty()
    if (list.isEmpty()) {
        item(key = "activity-empty") { EmptyState(Icons.Outlined.ChatBubbleOutline, "No activity yet", "Your comments show up here.", Modifier.animateItem()) }
        return
    }
    items(list, key = { "a-" + it.id }, contentType = { "activity" }) { a ->
        val navigator = LocalNavigator.current
        Column(
            Modifier
                .animateItem()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SakuraColors.Surface)
                .pressable(pressedScale = 0.98f) { a.animeId?.id?.let { id -> navigator.watchEpisode(id, a.episodeNumber ?: 1) } }
                .padding(14.dp),
        ) {
            Text(
                "Commented on ${a.animeId?.title ?: "an anime"}${a.episodeNumber?.let { " • Ep $it" } ?: ""}",
                style = MaterialTheme.typography.labelLarge,
                color = SakuraColors.Red,
            )
            Spacer(Modifier.height(4.dp))
            Text(a.content, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(timeAgo(a.createdAt), style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
        }
    }
}
