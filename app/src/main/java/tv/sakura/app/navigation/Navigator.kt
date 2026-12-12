package tv.sakura.app.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavHostController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavOptionsBuilder
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.AnimeRepository

/** Every screen-to-screen move in the app, so screens don't need the NavController. */
@Stable
class Navigator(private val nav: NavHostController, private val repo: AnimeRepository) {
    private fun go(route: Any, builder: NavOptionsBuilder.() -> Unit = {}) = nav.navigate(route) {
        launchSingleTop = true
        builder()
    }

    fun back() {
        if (!nav.popBackStack()) nav.navigate(HomeRoute)
    }

    fun anime(anime: Anime, sharedKey: String? = null) {
        repo.remember(anime)
        go(DetailRoute(anime.id, sharedKey.orEmpty()))
    }

    fun animeId(id: String) = go(DetailRoute(id))
    fun watch(anime: Anime, episode: Int = 0) {
        repo.remember(anime)
        go(WatchRoute(anime.id, episode))
    }
    fun watchEpisode(id: String, episode: Int) = go(WatchRoute(id, episode)) {
        // Switching episodes replaces the watch screen instead of stacking players.
        popUpTo<WatchRoute> { inclusive = true }
    }
    fun browse(list: String, title: String) = go(BrowseRoute(list, title))
    /** Plain search opens the Explore tab; a genre or query search is pushed on top of the current screen. */
    fun search(genre: String = "", query: String = "") =
        if (genre.isEmpty() && query.isEmpty()) tab(SearchRoute()) else go(SearchRoute(query, genre))
    fun voiceArtist(name: String, character: String = "", anime: String = "") = go(VoiceArtistRoute(name, character, anime))
    fun user(username: String) = go(PublicProfileRoute(username))
    fun login() = go(LoginRoute)
    fun register() = go(RegisterRoute) { popUpTo<LoginRoute> { inclusive = true } }
    fun loginFromRegister() = go(LoginRoute) { popUpTo<RegisterRoute> { inclusive = true } }
    fun forgotPassword() = go(ForgotPasswordRoute)
    fun security() = go(SecurityRoute)
    fun editProfile() = go(EditProfileRoute)
    fun help() = go(HelpRoute)
    fun community() = tab(CommunityRoute)
    fun profile() = tab(ProfileRoute)

    /** After logging in: leave the auth screens. */
    fun finishAuth() {
        if (!nav.popBackStack<LoginRoute>(inclusive = true) && !nav.popBackStack<RegisterRoute>(inclusive = true)) {
            tab(ProfileRoute)
        }
    }

    /**
     * Switch bottom-bar tab. Home is the start destination, so going there just pops back to it:
     * restoring a saved stack for it would bring back whatever had been pushed on top (e.g. Search).
     * Tapping the tab whose root screen is already showing does nothing.
     */
    fun tab(route: Any) {
        val current = nav.currentBackStackEntry?.destination
        if (route == HomeRoute) {
            if (!nav.popBackStack<HomeRoute>(inclusive = false)) nav.navigate(HomeRoute)
            return
        }
        if (current?.hierarchy?.any { it.hasRoute(route::class) } == true) return
        nav.navigate(route) {
            popUpTo(nav.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator") }
