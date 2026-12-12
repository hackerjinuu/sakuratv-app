package tv.sakura.app.feature.search

import tv.sakura.app.ui.components.SakuraButton
import tv.sakura.app.ui.components.ButtonKind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.width
import tv.sakura.app.core.data.Genre
import tv.sakura.app.navigation.LocalBottomBarInset
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.theme.Radius
import tv.sakura.app.ui.theme.SakuraMotion
import tv.sakura.app.ui.theme.Space
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.border
import tv.sakura.app.ui.components.pressable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.SearchRoute
import tv.sakura.app.ui.components.AnimeCardSkeleton
import tv.sakura.app.ui.components.AnimeGrid
import tv.sakura.app.ui.components.AnimeListItem
import tv.sakura.app.ui.components.EmptyState
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.LoadingMore
import tv.sakura.app.ui.components.PrimaryButton
import tv.sakura.app.ui.components.compactNumber
import tv.sakura.app.ui.theme.SakuraColors
import java.time.Year
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

@Composable
fun SearchScreen(route: SearchRoute) {
    val vm = sakuraViewModel(key = "search:${route.query}:${route.genre}") { SearchViewModel(it, route.query, route.genre) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val results by vm.loader.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val focus = LocalFocusManager.current
    val bottom = LocalBottomBarInset.current
    var showFilters by rememberSaveable { mutableStateOf(false) }
    // Nothing typed or filtered: show genre tiles above "Popular right now".
    val browsing = ui.query.isBlank() && ui.filters.activeCount == 0

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = Space.Screen, end = Space.XS, top = Space.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Explore", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = vm::toggleView) {
                Icon(if (ui.gridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView, "Change view")
            }
            IconButton(onClick = { showFilters = true }) {
                BadgedBox(badge = {
                    if (ui.filters.activeCount > 0) Badge(containerColor = SakuraColors.Red) { Text("${ui.filters.activeCount}") }
                }) { Icon(Icons.Rounded.Tune, "Filters") }
            }
        }
        TextField(
            value = ui.query,
            onValueChange = vm::setQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.Screen, vertical = Space.XS).height(52.dp),
            placeholder = { Text("Titles, genres, studios", color = SakuraColors.TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = SakuraColors.TextSecondary) },
            trailingIcon = {
                AnimatedVisibility(ui.query.isNotEmpty(), enter = fadeIn(SakuraMotion.effects()), exit = fadeOut(SakuraMotion.effects(150))) {
                    IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Rounded.Close, "Clear") }
                }
            },
            singleLine = true,
            shape = Radius.Pill,
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = SakuraColors.Surface2,
                unfocusedContainerColor = SakuraColors.Surface2,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = SakuraColors.Red,
            ),
        )

        val empty: @Composable () -> Unit = {
            EmptyState(Icons.Rounded.SearchOff, "No anime found", "Try a different title or fewer filters.")
        }
        val header: @Composable () -> Unit = {
            if (browsing) {
                BrowseHeader(ui.genres) { g -> focus.clearFocus(); vm.setFilters(ui.filters.copy(genres = setOf(g))) }
            } else {
                ResultsHeader(
                    filters = ui.filters,
                    genres = ui.genres,
                    total = results.total?.takeIf { !results.initialLoading && results.items.isNotEmpty() },
                    onFilters = vm::setFilters,
                )
            }
        }
        AnimatedContent(
            ui.gridView,
            transitionSpec = { fadeIn(SakuraMotion.effects(300, 90)) togetherWith fadeOut(SakuraMotion.effects(120)) },
            label = "view",
        ) { grid ->
            if (grid) {
                AnimeGrid(
                    state = results,
                    onAnime = { a, key -> focus.clearFocus(); navigator.anime(a, key) },
                    onLoadMore = vm.loader::loadMore,
                    onRetry = vm.loader::retry,
                    sharedPrefix = "search",
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Space.Screen, end = Space.Screen, top = Space.SM, bottom = bottom),
                    header = header,
                    empty = empty,
                )
            } else {
                val listState = rememberLazyListState()
                LaunchedEffect(listState) {
                    snapshotFlow {
                        val info = listState.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 6
                    }.distinctUntilChanged().filter { it }.collect { vm.loader.loadMore() }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Space.Screen, end = Space.Screen, top = Space.SM, bottom = bottom),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    item(key = "header") { header() }
                    when {
                        results.initialLoading -> items(6, key = { "sk$it" }) { AnimeCardSkeleton(Modifier.fillMaxWidth(0.4f)) }
                        results.items.isEmpty() && results.error != null -> item { ErrorState(results.error!!, vm.loader::retry) }
                        results.items.isEmpty() -> item { empty() }
                        else -> {
                            items(results.items, key = { it.id }, contentType = { "row" }) { anime ->
                                val key = "searchlist-${anime.id}"
                                AnimeListItem(anime, onClick = { navigator.anime(anime, key) }, sharedKey = key)
                            }
                            item(key = "more") { LoadingMore(results.loadingMore) }
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        FilterSheet(
            current = ui.filters,
            genres = ui.genres.map { it.name },
            onDismiss = { showFilters = false },
            onApply = { vm.setFilters(it); showFilters = false },
        )
    }
}

/** Rich, muted tile colors (Spotify Browse style); a genre always gets the same one. */
private val TileColors = listOf(
    0xFFB4233C, 0xFF7B4FA0, 0xFF1E3A6E, 0xFF1F7A5C, 0xFFC0471B, 0xFF4A6B8A,
    0xFF8A2D6E, 0xFF2F6B2A, 0xFF9A6A12, 0xFF5B3A78, 0xFF16697A, 0xFF7A2E2E,
).map { Color(it) }

private fun tileColor(index: Int) = TileColors[index.mod(TileColors.size)]

/** Genre tiles, then the title of the popular grid below. */
@Composable
private fun BrowseHeader(genres: List<Genre>, onGenre: (String) -> Unit) {
    Column(Modifier.padding(bottom = Space.XS)) {
        Text("Browse by genre", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Space.SM))
        val tiles = genres.take(12)
        if (tiles.isEmpty()) {
            repeat(3) {
                Row(Modifier.padding(bottom = Space.SM), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    repeat(2) { SkeletonBox(Modifier.weight(1f).height(84.dp), Radius.Card) }
                }
            }
        } else {
            tiles.chunked(2).forEachIndexed { r, row ->
                Row(Modifier.padding(bottom = Space.SM), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    row.forEachIndexed { c, g -> GenreTile(g, tileColor(r * 2 + c), Modifier.weight(1f)) { onGenre(g.name) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(Space.LG))
        Text("Popular right now", style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun GenreTile(genre: Genre, base: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(84.dp)
            .pressable(onClick = onClick)
            .clip(Radius.Card)
            .drawBehind {
                drawRect(Brush.linearGradient(listOf(base, lerp(base, Color.Black, 0.45f)), end = Offset(size.width, size.height)))
                // A soft highlight in the top-right corner gives the flat tile some depth.
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.height, center = Offset(size.width, 0f))
            }
            .padding(Space.MD),
    ) {
        Text(genre.name, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (genre.count > 0) {
            Text(
                "${compactNumber(genre.count)} titles",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }
    }
}

/** While searching or filtering: sort options, the chosen genres (tap to remove), and a count. */
@Composable
private fun ResultsHeader(filters: SearchFilters, genres: List<Genre>, total: Int?, onFilters: (SearchFilters) -> Unit) {
    Column(Modifier.padding(bottom = Space.XS), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.XS)) {
            items(SortOption.entries, key = { it.name }) { option ->
                SakuraChip(option.label, selected = filters.sort == option) { onFilters(filters.copy(sort = option)) }
            }
        }
        if (filters.genres.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.XS), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                filters.genres.forEach { g ->
                    Row(
                        Modifier
                            .pressable(pressedScale = 0.95f) { onFilters(filters.copy(genres = filters.genres - g)) }
                            .clip(Radius.Pill)
                            .background(tileColor(genres.indexOfFirst { it.name == g }.takeIf { it >= 0 } ?: g.length))
                            .padding(start = Space.SM, end = Space.XS, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(g, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.Close, "Remove $g", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        if (total != null) {
            Text("${compactNumber(total)} results", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary)
        }
    }
}

@Composable
fun SakuraChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = SakuraColors.Surface2,
            labelColor = SakuraColors.TextSecondary,
            selectedContainerColor = SakuraColors.Red,
            selectedLabelColor = Color.White,
        ),
        border = null,
    )
}

@Composable
private fun FilterSheet(
    current: SearchFilters,
    genres: List<String>,
    onDismiss: () -> Unit,
    onApply: (SearchFilters) -> Unit,
) {
    var draft by remember { mutableStateOf(current) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val thisYear = remember { Year.now().value }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = SakuraColors.Surface1, shape = Radius.Sheet) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Filters", style = MaterialTheme.typography.headlineSmall)

            SheetSection("Genres")
            if (genres.isEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(4) { Box(Modifier.size(70.dp, 32.dp).clip(RoundedCornerShape(50)).background(SakuraColors.SurfaceHigh)) } }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                genres.forEach { g ->
                    SakuraChip(g, selected = g in draft.genres) {
                        draft = draft.copy(genres = if (g in draft.genres) draft.genres - g else draft.genres + g)
                    }
                }
            }

            SheetSection("Type")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TYPES.forEach { t -> SakuraChip(t, selected = draft.type == t) { draft = draft.copy(type = t) } }
            }

            SheetSection("Status")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                STATUSES.forEach { s -> SakuraChip(s, selected = draft.status == s) { draft = draft.copy(status = s) } }
            }

            SheetSection("Year")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { SakuraChip("Any", selected = draft.year == null) { draft = draft.copy(year = null) } }
                items((thisYear downTo 1980).toList(), key = { it }) { y ->
                    SakuraChip(y.toString(), selected = draft.year == y) { draft = draft.copy(year = y) }
                }
            }

            SheetSection(if (draft.minScore == 0) "Minimum score: any" else "Minimum score: ${draft.minScore}+")
            Slider(
                value = draft.minScore.toFloat(),
                onValueChange = { draft = draft.copy(minScore = it.toInt()) },
                valueRange = 0f..9f,
                steps = 8,
                colors = SliderDefaults.colors(thumbColor = SakuraColors.Red, activeTrackColor = SakuraColors.Red),
            )

            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SakuraButton("Reset", { draft = SearchFilters(sort = draft.sort) }, Modifier.weight(1f), kind = ButtonKind.Secondary, height = 50.dp)
                PrimaryButton("Show results", onClick = { onApply(draft) }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SheetSection(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
}
