package tv.sakura.app.feature.browse

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Page
import tv.sakura.app.core.PagedLoader
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.navigation.BrowseRoute
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.ui.components.AnimeGrid
import tv.sakura.app.ui.components.BackTopBar
import tv.sakura.app.ui.components.EmptyState
import tv.sakura.app.ui.theme.SakuraColors

class BrowseViewModel(app: AppContainer, list: String) : ViewModel() {
    val loader = PagedLoader<Anime>(viewModelScope, key = { it.id }) { page ->
        app.anime.list(list, page).map { Page(it.results, it.pagination.totalPages, it.pagination.totalResults) }
    }.also { it.reset() }
}

/** "See all" for a home row: trending, popular, top-rated or latest. */
@Composable
fun BrowseScreen(route: BrowseRoute) {
    val vm = sakuraViewModel(key = route.list) { BrowseViewModel(it, route.list) }
    val state by vm.loader.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = SakuraColors.Background,
        topBar = { BackTopBar(route.title, scroll) },
    ) { padding ->
        AnimeGrid(
            state = state,
            onAnime = navigator::anime,
            onLoadMore = vm.loader::loadMore,
            onRetry = vm.loader::retry,
            sharedPrefix = "browse-${route.list}",
            modifier = Modifier.fillMaxSize().padding(padding),
            empty = { EmptyState(Icons.Outlined.Movie, "Nothing here yet", "Check back soon.") },
        )
    }
}
