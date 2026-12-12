package tv.sakura.app.feature.watch

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.roundToInt
import tv.sakura.app.core.data.VotesResponse
import tv.sakura.app.ui.components.EpisodeListRow
import tv.sakura.app.ui.components.EpisodeRangeChips
import tv.sakura.app.ui.components.RowDivider
import tv.sakura.app.ui.components.episodeRanges
import tv.sakura.app.ui.components.episodeLength
import tv.sakura.app.ui.components.SakuraSpinner
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import tv.sakura.app.ui.components.BackdropImage
import tv.sakura.app.ui.components.ButtonKind
import tv.sakura.app.ui.components.SakuraButton
import tv.sakura.app.ui.components.SectionTitle
import tv.sakura.app.ui.theme.Radius
import tv.sakura.app.ui.theme.SakuraMotion
import tv.sakura.app.ui.theme.SakuraType
import tv.sakura.app.ui.theme.Space
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.json.JSONObject
import tv.sakura.app.core.Load
import tv.sakura.app.core.LocalAppContainer
import tv.sakura.app.core.LocalPlayerHost
import tv.sakura.app.core.data.Episode
import tv.sakura.app.core.data.StreamSource
import tv.sakura.app.core.network.EmbedPolicy
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.LocalSnackbar
import tv.sakura.app.navigation.WatchRoute
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.PosterImage
import tv.sakura.app.ui.components.SectionHeader
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.components.shareLink
import tv.sakura.app.ui.theme.SakuraColors

@Composable
fun WatchScreen(route: WatchRoute) {
    val vm = sakuraViewModel(key = "watch:${route.id}") { WatchViewModel(it, route.id, route.ep) }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val host = LocalPlayerHost.current
    val container = LocalAppContainer.current
    val snackbar = LocalSnackbar.current
    val context = LocalContext.current
    val siteOrigin = remember { container.siteUrl.toString().trimEnd('/') }

    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var customView by remember { mutableStateOf<Pair<View, WebChromeClient.CustomViewCallback>?>(null) }
    val webView = rememberPlayerWebView(
        siteOrigin = siteOrigin,
        onShowFullscreen = { view, callback -> customView = view to callback },
        onHideFullscreen = { customView = null },
    )

    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    // The player loads here once per server/episode, whatever layout shows it. Zokoanime's
    // options go in its URL then; later toggle changes are sent as commands, so playback never
    // reloads (VideoPlayerSection.jsx `iframeSrc`).
    val source = state.currentSource
    val embedUrl = source?.embedUrl?.takeIf { state.started }
    val managed = EmbedPolicy.isZokoanimeManaged(embedUrl)
    LaunchedEffect(webView, embedUrl, state.episode) {
        val s = vm.state.value
        val src = embedUrl?.let {
            if (managed) EmbedPolicy.buildZokoanimeUrl(it, autoplay = true, autoNext = s.autoNext, autoSkip = s.autoSkip, time = s.savedTime)
            else it
        }
        webView.play(src, siteOrigin)
    }

    // Fullscreen = landscape without system bars, from our button, the player's own, or Zokoanime's request.
    val immersive = fullscreen || customView != null
    LaunchedEffect(immersive) { host.setFullscreen(immersive) }
    DisposableEffect(Unit) { onDispose { host.setFullscreen(false); host.setPipEnabled(false) } }

    // Zokoanime bridge (useZokoanimeBridge.js): flags follow the toggles, events drive the screen.
    fun cmd(type: String, build: JSONObject.() -> Unit) = webView.command(JSONObject().put("type", type).apply(build))
    LaunchedEffect(managed, state.autoPlay) { if (managed) cmd("autoplay") { put("on", state.autoPlay) } }
    LaunchedEffect(managed, state.autoSkip) { if (managed) cmd("autoskip") { put("on", state.autoSkip) } }
    LaunchedEffect(managed, state.autoNext) { if (managed) cmd("autonext") { put("on", state.autoNext) } }
    LaunchedEffect(managed, immersive) { if (managed) cmd("fullscreen") { put("active", immersive) } }
    val currentImmersive by rememberUpdatedState(immersive)
    val currentId by rememberUpdatedState(source?.id)
    DisposableEffect(webView, vm) {
        webView.onPlayerEvent = { msg ->
            when (msg.optString("type")) {
                "frame-load" -> vm.onPlayerLoaded()
                "ready" -> { vm.onPlayerLoaded(); cmd("fullscreen") { put("active", currentImmersive) } }
                "time" -> if (msg.has("position")) vm.saveProgress(msg.optDouble("position"), msg.optDouble("duration", 0.0))
                "watching-log" -> if (msg.has("currentTime")) vm.saveProgress(msg.optDouble("currentTime"), msg.optDouble("duration", 0.0))
                "pause" -> vm.flushProgressNow()
                "skipped" -> vm.onSkipped(outro = msg.optString("name") == "outro")
                "ended" -> vm.onEnded(if (msg.has("auto_next")) msg.optBoolean("auto_next") else null)
                "error" -> vm.markServerFailed(currentId)
                "fullscreen" -> when (msg.optString("request")) {
                    "enter" -> fullscreen = true
                    "exit" -> fullscreen = false
                }
            }
        }
        onDispose { webView.onPlayerEvent = null }
    }

    // Leaving the app while a video is up shrinks it into picture-in-picture.
    val hasVideo = embedUrl != null
    LaunchedEffect(hasVideo) { host.setPipEnabled(hasVideo) }

    // Pause the player when the screen is no longer visible (but not in PiP).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> webView.onPause()
                Lifecycle.Event.ON_START -> webView.onResume()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = immersive) {
        customView?.second?.onCustomViewHidden()
        customView = null
        fullscreen = false
    }

    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 720 || (config.screenWidthDp >= 600 && config.screenWidthDp > config.screenHeightDp)

    val player: @Composable (Modifier) -> Unit = { modifier ->
        PlayerBox(
            state = state,
            webView = webView,
            fullscreen = immersive,
            onPlay = vm::play,
            onRetry = vm::retrySources,
            onToggleFullscreen = { fullscreen = !fullscreen },
            modifier = modifier,
        )
    }

    when {
        host.isInPictureInPicture -> Box(Modifier.fillMaxSize().background(Color.Black)) { player(Modifier.fillMaxSize()) }
        customView != null -> {
            val view = customView!!.first
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (view.parent as? ViewGroup)?.removeView(view)
                        addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                },
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        }
        fullscreen -> Box(Modifier.fillMaxSize().background(Color.Black)) { player(Modifier.fillMaxSize()) }
        wide -> Row(Modifier.fillMaxSize().background(SakuraColors.Background)) {
            // Tablets and landscape: the player on the left, everything else scrolls on the right.
            Box(
                Modifier.weight(0.6f).fillMaxHeight().background(Color.Black).statusBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                player(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            }
            Box(Modifier.weight(0.4f).fillMaxHeight().statusBarsPadding()) {
                WatchDetails(
                    state = state,
                    isLoggedIn = session.isLoggedIn,
                    myId = session.user?.id,
                    vm = vm,
                    onShare = {
                        state.anime?.let { a ->
                            context.shareLink(container.siteLink("/watch?id=${a.id}&ep=${state.episode}"), "${a.displayTitle} – Episode ${state.episode}")
                        }
                    },
                )
            }
        }
        else -> Column(Modifier.fillMaxSize().background(SakuraColors.Background)) {
            // Player pinned at the top; everything else scrolls beneath it.
            Box(Modifier.background(Color.Black).statusBarsPadding()) {
                player(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            }
            WatchDetails(
                state = state,
                isLoggedIn = session.isLoggedIn,
                myId = session.user?.id,
                vm = vm,
                onShare = {
                    state.anime?.let { a ->
                        context.shareLink(container.siteLink("/watch?id=${a.id}&ep=${state.episode}"), "${a.displayTitle} – Episode ${state.episode}")
                    }
                },
            )
        }
    }
}

private enum class Phase { Loading, Error, None, Ready, Playing }

@Composable
private fun PlayerBox(
    state: WatchState,
    webView: PlayerWebView,
    fullscreen: Boolean,
    onPlay: () -> Unit,
    onRetry: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier,
) {
    val navigator = LocalNavigator.current
    val host = LocalPlayerHost.current
    val source = state.currentSource
    val phase = when {
        state.started && source != null -> Phase.Playing
        state.anime == null || state.sources is Load.Loading -> Phase.Loading
        state.sources is Load.Failed || state.allFailed -> Phase.Error
        source == null -> Phase.None
        else -> Phase.Ready
    }
    // Our back/fullscreen buttons sit over the embed's own controls, so while a video is up they
    // fade out after a few seconds and come back whenever the video is touched.
    var touches by remember { mutableIntStateOf(0) }
    var controlsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(touches, phase) {
        controlsVisible = true
        if (phase == Phase.Playing) {
            delay(3500)
            controlsVisible = false
        }
    }
    DisposableEffect(webView) {
        webView.onTouched = { touches++ }
        onDispose { webView.onTouched = null }
    }
    Box(modifier.background(Color.Black)) {
        if (phase == Phase.Playing) {
            EmbedPlayer(webView, Modifier.fillMaxSize())
        }
        AnimatedContent(
            targetState = phase,
            transitionSpec = { fadeIn(SakuraMotion.effectsSlow()) togetherWith fadeOut(SakuraMotion.effects(200)) },
            modifier = Modifier.fillMaxSize(),
            label = "playerState",
        ) { p ->
            when (p) {
                Phase.Loading -> Backdrop(state.anime?.imageUrl, dim = 0.7f) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SakuraSpinner(size = 40.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("Loading servers…", style = MaterialTheme.typography.bodySmall, color = Color.White)
                    }
                }
                Phase.Error -> PlayerMessage(
                    if (state.allFailed) "No server could load this episode" else "Could not load the servers",
                    if (state.allFailed) "Every server timed out. Please try again in a moment."
                    else (state.sources as? Load.Failed)?.message ?: "Video servers are unavailable. Please retry.",
                    onRetry,
                )
                Phase.None -> PlayerMessage(
                    "Video Not Available",
                    "No video server is available for this episode. Please check back later.",
                    onRetry,
                    icon = Icons.Rounded.VideocamOff,
                )
                Phase.Ready -> Backdrop(state.anime?.imageUrl, dim = 0.5f, blur = true, onClick = onPlay) {
                    // The website's big red play button, popping in on a spring.
                    var shown by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { shown = true }
                    val scale by animateFloatAsState(if (shown) 1f else 0.6f, SakuraMotion.spatialGentle(), label = "play")
                    Box(
                        Modifier
                            .scale(scale)
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(SakuraColors.Red.copy(alpha = 0.88f))
                            .pressable(pressedScale = 0.9f, onClick = onPlay),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.PlayArrow, "Play video", tint = Color.White, modifier = Modifier.size(44.dp)) }
                }
                Phase.Playing -> Box(Modifier.fillMaxSize())
            }
        }
        // While the player page loads: the website's pulsing skeleton over the frame.
        AnimatedVisibility(
            visible = phase == Phase.Playing && state.playerLoading,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.matchParentSize(),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                SkeletonBox(Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)))
                    Row {
                        Box(Modifier.width(90.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.12f)))
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.width(60.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.12f)))
                    }
                }
                Text(
                    source?.server.orEmpty(),
                    Modifier.align(Alignment.Center),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        state.skipNotice?.let { notice ->
            Text(
                notice,
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 60.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        AnimatedVisibility(
            visible = controlsVisible && !host.isInPictureInPicture,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.matchParentSize(),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (!fullscreen) {
                    IconButton(
                        onClick = navigator::back,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)),
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
                }
                if (phase == Phase.Playing) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)),
                    ) {
                        Icon(if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White)
                    }
                }
            }
        }
    }
}

/** The episode poster behind the player states, dimmed (and softly blurred when asked). */
@Composable
private fun Backdrop(imageUrl: String?, dim: Float, blur: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().then(if (onClick != null) Modifier.pressable(pressedScale = 1f, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl != null) {
            if (blur) BackdropImage(imageUrl, Modifier.fillMaxSize())
            else PosterImage(imageUrl, Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp))
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        content()
    }
}

@Composable
private fun PlayerMessage(
    title: String,
    message: String,
    onRetry: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Refresh,
) {
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = SakuraColors.TextSecondary, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(message, color = SakuraColors.TextSecondary, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onRetry) {
            Icon(Icons.Rounded.Refresh, null, tint = SakuraColors.Red, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Try again", color = SakuraColors.Red, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WatchDetails(
    state: WatchState,
    isLoggedIn: Boolean,
    myId: String?,
    vm: WatchViewModel,
    onShare: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val anime = state.anime
    var showComments by rememberSaveable { mutableStateOf(false) }
    var showPlayback by rememberSaveable { mutableStateOf(false) }

    val episodes = state.episodes
    val info = remember(anime) {
        anime?.episodesList.orEmpty().mapNotNull { e -> e.number?.let { it to e } }.toMap()
    }
    fun titleOf(n: Int) = info[n]?.title?.takeIf { it.isNotBlank() && it != "Unknown Title" }
    val ranges = remember(episodes) { episodeRanges(episodes) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.episode, ranges) {
        ranges.indexOfFirst { state.episode in it }.takeIf { it >= 0 }?.let { page = it }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val shown = remember(episodes, ranges, page, query, info) {
        val q = query.trim().lowercase()
        when {
            q.isNotEmpty() -> episodes.filter { n -> n.toString().contains(q) || titleOf(n)?.lowercase()?.contains(q) == true }
            else -> ranges.getOrNull(page)?.let { r -> episodes.filter { it in r } } ?: episodes
        }
    }
    val index = episodes.indexOf(state.episode)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.Huge)) {
        item(key = "title", contentType = "title") {
            Column(Modifier.padding(start = Space.Screen, end = Space.Screen, top = Space.LG)) {
                if (anime == null) {
                    SkeletonBox(Modifier.width(160.dp).height(14.dp))
                    Spacer(Modifier.height(Space.XS))
                    SkeletonBox(Modifier.width(240.dp).height(26.dp))
                    Spacer(Modifier.height(Space.XS))
                    SkeletonBox(Modifier.width(140.dp).height(12.dp))
                } else {
                    Row(
                        Modifier.pressable(pressedScale = 0.98f) { navigator.anime(anime) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            anime.displayTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = SakuraColors.Red,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(Icons.Rounded.ChevronRight, "Open ${anime.displayTitle}", tint = SakuraColors.Red, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(Space.XXS))
                    Text(
                        state.episodeTitle?.let { "E${state.episode} · $it" } ?: "Episode ${state.episode}",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(Space.XXS))
                    val track = state.sources.dataOrNull?.takeIf { it.isNotEmpty() }?.let { trackName(state.activeTrack) }
                    Text(
                        listOfNotNull(
                            "Episode ${state.episode} of ${episodes.size}",
                            track,
                            episodeLength(info[state.episode]?.durationSeconds),
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = SakuraColors.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }

        item(key = "actions", contentType = "actions") {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.XS).padding(top = Space.LG)) {
                WatchAction(Icons.Rounded.SkipPrevious, "Previous", enabled = index > 0, onClick = vm::previousEpisode, modifier = Modifier.weight(1f))
                WatchAction(Icons.Rounded.SkipNext, "Next", enabled = index in 0 until episodes.lastIndex, onClick = vm::nextEpisode, modifier = Modifier.weight(1f))
                WatchAction(Icons.Rounded.Share, "Share", onClick = onShare, modifier = Modifier.weight(1f))
                WatchAction(Icons.Rounded.Tune, "Playback", onClick = { showPlayback = true }, modifier = Modifier.weight(1f))
            }
        }

        item(key = "source", contentType = "source") { SourceCard(state, vm) }

        item(key = "votes", contentType = "votes") {
            Reactions(state.votes, onVote = { if (isLoggedIn) vm.vote(it) else navigator.login() })
        }

        item(key = "comments", contentType = "commentsPreview") {
            CommentsPreview(state) { showComments = true }
        }

        if (state.characters.isNotEmpty() && anime != null) {
            item(key = "characters", contentType = "characters") {
                Column(Modifier.padding(top = Space.XL)) {
                    SectionTitle("Characters")
                    LazyRow(contentPadding = PaddingValues(horizontal = Space.Screen, vertical = Space.SM), horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                        items(state.characters, key = { it.name + it.role }) { c ->
                            Column(
                                Modifier.width(76.dp).pressable {
                                    c.voiceActor?.takeIf { it.isNotBlank() }?.let { navigator.voiceArtist(it, c.nameEnglish ?: c.name, anime.displayTitle) }
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                PosterImage(c.imageUrl, Modifier.size(64.dp), shape = CircleShape)
                                Spacer(Modifier.height(Space.XS))
                                Text(
                                    c.nameEnglish ?: c.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "epHeader", contentType = "epHeader") {
            Column(Modifier.padding(top = Space.XL)) {
                Row(Modifier.padding(start = Space.Screen, end = Space.XS), verticalAlignment = Alignment.CenterVertically) {
                    Text("Episodes", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.width(Space.XS))
                    Text(episodes.size.toString(), style = SakuraType.Tabular, color = SakuraColors.TextMuted)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, if (searching) "Close search" else "Search episodes")
                    }
                }
                AnimatedVisibility(
                    visible = searching,
                    enter = fadeIn(SakuraMotion.effects()) + expandVertically(SakuraMotion.spatialGentle()),
                    exit = fadeOut(SakuraMotion.effects(150)) + shrinkVertically(SakuraMotion.spatialGentle()),
                ) {
                    Row(
                        Modifier
                            .padding(horizontal = Space.Screen, vertical = Space.XS)
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(Radius.Pill)
                            .background(SakuraColors.Surface2)
                            .padding(horizontal = Space.MD),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = SakuraColors.TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Space.XS))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("Episode number or title", color = SakuraColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it.take(40) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = SakuraColors.TextPrimary),
                                cursorBrush = SolidColor(SakuraColors.Red),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (query.isBlank()) EpisodeRangeChips(ranges, page, { page = it }, Modifier.padding(vertical = Space.XS))
                Spacer(Modifier.height(Space.XXS))
            }
        }

        if (shown.isEmpty()) {
            item(key = "noEpisodes") {
                Text(
                    "No episodes found.",
                    color = SakuraColors.TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = Space.Screen, vertical = Space.SM),
                )
            }
        } else {
            items(shown, key = { "ep-$it" }, contentType = { "episode" }) { n ->
                Column {
                    EpisodeListRow(n, titleOf(n), info[n]?.durationSeconds, playing = n == state.episode, onClick = { vm.selectEpisode(n) })
                    if (n != shown.last()) RowDivider()
                }
            }
        }

        if (state.animeError != null && anime == null) {
            item(key = "animeError") { ErrorState(state.animeError, vm::retryAnime) }
        }
    }

    if (showComments) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showComments = false },
            sheetState = sheet,
            containerColor = SakuraColors.Surface1,
            shape = Radius.Sheet,
        ) {
            LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.92f).imePadding(), contentPadding = PaddingValues(bottom = Space.XXL)) {
                commentsSection(state, isLoggedIn, myId, vm, onLogin = { showComments = false; navigator.login() }, onUser = { showComments = false; navigator.user(it) })
            }
        }
    }

    if (showPlayback) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPlayback = false },
            sheetState = sheet,
            containerColor = SakuraColors.Surface1,
            shape = Radius.Sheet,
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = Space.XXL)) {
                Text("Playback", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = Space.Screen, vertical = Space.XS))
                SwitchRow("Auto Play", "Start the video as soon as the player loads.", state.autoPlay, vm::setAutoPlay)
                RowDivider(start = Space.Screen)
                SwitchRow("Auto Next", "Play the next episode when this one ends.", state.autoNext, vm::setAutoNext)
                RowDivider(start = Space.Screen)
                SwitchRow("Auto Skip", "Skip intros and outros when the player knows them.", state.autoSkip, vm::setAutoSkip)
            }
        }
    }
}

private fun trackName(track: String) = when (track) {
    "hindi" -> "Hindi"
    "sub" -> "Sub"
    "dub" -> "Dub"
    else -> track.replaceFirstChar { it.uppercase() }
}

/** An icon over a small label, YouTube-style, for the row under the player. */
@Composable
private fun WatchAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Column(
        modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.32f }
            .then(if (enabled) Modifier.pressable(pressedScale = 0.9f, haptic = true, onClick = onClick) else Modifier)
            .padding(vertical = Space.XS),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(SakuraColors.Surface2), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = SakuraColors.TextPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary)
    }
}

@Composable
private fun SwitchRow(title: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 1f) { onChange(!checked) }
            .padding(horizontal = Space.Screen, vertical = Space.MD),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Space.MD)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(note, style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SakuraColors.Red,
                checkedBorderColor = SakuraColors.Red,
                uncheckedThumbColor = SakuraColors.TextSecondary,
                uncheckedTrackColor = SakuraColors.Surface3,
                uncheckedBorderColor = SakuraColors.Surface4,
            ),
        )
    }
}

/**
 * Audio and server as one grouped card, like a settings group: a compact segmented control
 * on top, the server picker below. While servers load it keeps the same shape.
 */
@Composable
private fun SourceCard(state: WatchState, vm: WatchViewModel) {
    val all = state.sources.dataOrNull.orEmpty()
    if (all.isEmpty() && state.sources !is Load.Loading) return
    Column(
        Modifier
            .padding(horizontal = Space.Screen)
            .padding(top = Space.LG)
            .fillMaxWidth()
            .clip(Radius.Card)
            .background(SakuraColors.Surface1),
    ) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.MD), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Translate, null, tint = SakuraColors.TextSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Space.SM))
            Text("Audio", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (all.isEmpty()) {
                SkeletonBox(Modifier.width(168.dp).height(32.dp), Radius.Button)
            } else {
                val tracks = listOf("dub" to "Dub", "sub" to "Sub", "hindi" to "Hindi")
                Segmented(
                    labels = tracks.map { it.second },
                    selected = tracks.indexOfFirst { it.first == state.activeTrack },
                    enabled = tracks.map { state.trackCount(it.first) > 0 },
                    onSelect = { vm.selectTrack(tracks[it].first) },
                    modifier = Modifier.width(184.dp),
                )
            }
        }
        Box(Modifier.padding(start = Space.MD + 30.dp).fillMaxWidth().height(1.dp).background(SakuraColors.Hairline))
        if (all.isEmpty()) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = Space.MD), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Dns, null, tint = SakuraColors.TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Space.SM))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBox(Modifier.width(140.dp).height(12.dp))
                    SkeletonBox(Modifier.width(90.dp).height(10.dp))
                }
            }
        } else {
            ServerPicker(state, onSelect = vm::selectServer)
        }
    }
}

/** A compact segmented control whose red thumb glides between options on a calm spring. */
@Composable
private fun Segmented(labels: List<String>, selected: Int, enabled: List<Boolean>, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).background(SakuraColors.Surface3).padding(3.dp),
    ) {
        val w = maxWidth / labels.size
        val x by animateDpAsState(w * selected.coerceAtLeast(0), SakuraMotion.spatialCalm(), label = "segment")
        if (selected >= 0) {
            Box(
                Modifier
                    .graphicsLayer { translationX = x.toPx() }
                    .width(w)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SakuraColors.Red)
            )
        }
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                val ok = enabled.getOrElse(i) { true }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (ok) Modifier.pressable(pressedScale = 0.96f) { onSelect(i) } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        color = when {
                            on -> Color.White
                            ok -> SakuraColors.TextSecondary
                            else -> SakuraColors.TextMuted.copy(alpha = 0.45f)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerPicker(state: WatchState, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = state.currentSource
    val count = state.trackSources.size
    fun label(s: StreamSource) = s.server + (s.quality?.let { " · $it" } ?: "")
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .pressable(pressedScale = 0.99f) { open = true }
                .padding(horizontal = Space.MD),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Dns, null, tint = SakuraColors.TextSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Space.SM))
            Column(Modifier.weight(1f)) {
                Text(
                    current?.let(::label) ?: "Choose a server",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        current != null && current.id in state.failedIds -> "This server failed. Try another one."
                        count > 1 -> "$count servers  ·  tap to switch if it won't play"
                        else -> "1 server"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (current != null && current.id in state.failedIds) SakuraColors.Red else SakuraColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.UnfoldMore, "Change server", tint = SakuraColors.TextSecondary, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = SakuraColors.Surface3,
            shape = Radius.Button,
        ) {
            state.trackSources.forEach { s ->
                val selected = s.id == current?.id
                val failed = s.id in state.failedIds
                DropdownMenuItem(
                    text = {
                        Text(
                            label(s) + if (failed) "  (failed)" else "",
                            color = when {
                                selected -> SakuraColors.TextPrimary
                                failed -> SakuraColors.TextMuted
                                else -> SakuraColors.TextSecondary
                            },
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    trailingIcon = if (selected) {
                        { Icon(Icons.Rounded.Check, null, tint = SakuraColors.Red, modifier = Modifier.size(18.dp)) }
                    } else null,
                    onClick = { open = false; onSelect(s.id) },
                )
            }
        }
    }
}

private data class Reaction(val key: String, val label: String, val icon: ImageVector)
private val REACTIONS = listOf(
    Reaction("bad", "Boring", Icons.Rounded.SentimentDissatisfied),
    Reaction("good", "Great", Icons.Rounded.SentimentSatisfied),
    Reaction("excellent", "Amazing", Icons.Rounded.SentimentVerySatisfied),
)

/** Three reaction pills; each fills in the background with its share of the votes. */
@Composable
private fun Reactions(votes: VotesResponse?, onVote: (String) -> Unit) {
    val counts = votes?.voteCounts
    val total = counts?.total ?: 0
    Column(Modifier.padding(horizontal = Space.Screen).padding(top = Space.XL)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rate this episode", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(if (total == 1) "1 vote" else "$total votes", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextMuted)
        }
        Spacer(Modifier.height(Space.SM))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.XS)) {
            REACTIONS.forEach { r ->
                val n = when (r.key) { "bad" -> counts?.bad; "good" -> counts?.good; else -> counts?.excellent } ?: 0
                val share = if (total > 0) n.toFloat() / total else 0f
                val fill by animateFloatAsState(share, SakuraMotion.spatialCalm(), label = "voteFill")
                val selected = votes?.userVote == r.key
                val tint by animateColorAsState(if (selected) SakuraColors.Red else SakuraColors.TextSecondary, SakuraMotion.effects(), label = "voteTint")
                Box(
                    Modifier
                        .weight(1f)
                        .height(56.dp)
                        .pressable(pressedScale = 0.94f, haptic = true) { onVote(r.key) }
                        .clip(Radius.Button)
                        .background(SakuraColors.Surface1)
                        .border(1.dp, if (selected) SakuraColors.Red.copy(alpha = 0.7f) else Color.Transparent, Radius.Button),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fill.coerceIn(0f, 1f))
                            .background(if (selected) SakuraColors.RedSoft else SakuraColors.Surface3)
                    )
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(r.icon, null, tint = tint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(r.label, style = MaterialTheme.typography.labelLarge, color = SakuraColors.TextPrimary)
                        }
                        Text("${(share * 100).roundToInt()}%", style = SakuraType.Tabular.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize), color = SakuraColors.TextMuted)
                    }
                }
            }
        }
    }
}

/** The comment count and the newest comment; opens the full thread in a sheet. */
@Composable
private fun CommentsPreview(state: WatchState, onOpen: () -> Unit) {
    val comments = state.comments.dataOrNull
    Column(
        Modifier
            .padding(horizontal = Space.Screen)
            .padding(top = Space.LG)
            .fillMaxWidth()
            .pressable(pressedScale = 0.98f, onClick = onOpen)
            .clip(Radius.Card)
            .background(SakuraColors.Surface1)
            .padding(Space.MD),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Comments", style = MaterialTheme.typography.titleSmall)
            if (comments != null) {
                Spacer(Modifier.width(Space.XS))
                Text(comments.size.toString(), style = SakuraType.Tabular, color = SakuraColors.TextMuted)
            }
            Spacer(Modifier.weight(1f))
            Text("View all", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary)
            Icon(Icons.Rounded.ChevronRight, null, tint = SakuraColors.TextSecondary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(Space.SM))
        val first = comments?.firstOrNull()
        Row(verticalAlignment = Alignment.CenterVertically) {
            val name = first?.userId?.username
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(if (first == null) SakuraColors.Surface3 else SakuraColors.RedSoft),
                contentAlignment = Alignment.Center,
            ) {
                if (name != null) {
                    Text(name.take(1).uppercase(), style = MaterialTheme.typography.labelMedium, color = SakuraColors.Red)
                } else {
                    Icon(Icons.Rounded.ChatBubbleOutline, null, tint = SakuraColors.TextMuted, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(Space.SM))
            Text(
                when {
                    state.comments is Load.Loading -> "Loading comments…"
                    first == null -> "No comments yet. Start the conversation."
                    first.isSpoiler -> "Spoiler hidden. Tap to reveal."
                    else -> first.content
                },
                style = MaterialTheme.typography.bodySmall,
                color = SakuraColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.commentsSection(
    state: WatchState,
    isLoggedIn: Boolean,
    myId: String?,
    vm: WatchViewModel,
    onLogin: () -> Unit,
    onUser: (String) -> Unit,
) {
    val count = state.comments.dataOrNull?.size
    item(key = "commentsHeader", contentType = "commentsHeader") {
        Column(Modifier.padding(top = Space.XS)) {
            SectionTitle(if (count != null) "Comments  $count" else "Comments")
            Spacer(Modifier.height(10.dp))
            if (isLoggedIn) {
                CommentInput(posting = state.posting, onPost = vm::postComment)
            } else {
                Row(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SakuraColors.Surface)
                        .pressable(pressedScale = 0.98f, onClick = onLogin)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.ChatBubbleOutline, null, tint = SakuraColors.Red)
                    Spacer(Modifier.width(10.dp))
                    Text("Log in to join the discussion", color = SakuraColors.TextSecondary)
                }
            }
        }
    }
    when (val c = state.comments) {
        is Load.Loading -> items(3, key = { "csk$it" }) {
            Row(Modifier.padding(16.dp, 10.dp)) {
                SkeletonBox(Modifier.size(38.dp), CircleShape)
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBox(Modifier.width(120.dp).height(12.dp))
                    SkeletonBox(Modifier.fillMaxWidth().height(12.dp))
                }
            }
        }
        is Load.Failed -> item(key = "commentsError") { ErrorState(c.message, vm::loadComments) }
        is Load.Ready -> if (c.data.isEmpty()) {
            item(key = "noComments") {
                Text(
                    "No comments yet. Be the first!",
                    color = SakuraColors.TextSecondary,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            items(c.data, key = { it.id }, contentType = { "comment" }) { comment ->
                CommentItem(
                    comment = comment,
                    myId = myId,
                    canInteract = isLoggedIn,
                    onLike = { vm.likeComment(comment.id) },
                    onLikeReply = { vm.likeReply(comment.id, it) },
                    onReply = { text, done -> vm.postReply(comment.id, text, done) },
                    onUser = onUser,
                    onLogin = onLogin,
                )
            }
        }
    }
}
