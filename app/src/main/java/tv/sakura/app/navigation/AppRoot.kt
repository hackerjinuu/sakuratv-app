package tv.sakura.app.navigation

import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import tv.sakura.app.core.LocalAppContainer
import tv.sakura.app.core.LocalPlayerHost
import tv.sakura.app.feature.auth.ForgotPasswordScreen
import tv.sakura.app.feature.auth.LoginScreen
import tv.sakura.app.feature.auth.RegisterScreen
import tv.sakura.app.feature.auth.ResetPasswordScreen
import tv.sakura.app.feature.auth.VerifyEmailScreen
import tv.sakura.app.feature.browse.BrowseScreen
import tv.sakura.app.feature.community.CommunityScreen
import tv.sakura.app.feature.detail.DetailScreen
import tv.sakura.app.feature.help.HelpScreen
import tv.sakura.app.feature.home.HomeScreen
import tv.sakura.app.feature.profile.EditProfileScreen
import tv.sakura.app.feature.profile.ProfileScreen
import tv.sakura.app.feature.profile.SecurityScreen
import tv.sakura.app.feature.publicprofile.PublicProfileScreen
import tv.sakura.app.feature.search.SearchScreen
import tv.sakura.app.feature.voiceartist.VoiceArtistScreen
import tv.sakura.app.feature.watch.WatchScreen
import tv.sakura.app.ui.components.LocalNavAnimatedScope
import tv.sakura.app.ui.components.LocalSharedTransitionScope
import tv.sakura.app.ui.components.Avatar
import tv.sakura.app.ui.components.ShimmerHost
import tv.sakura.app.ui.theme.SakuraColors
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.VisibilityThreshold
import tv.sakura.app.ui.theme.SakuraMotion
import androidx.compose.material3.LocalContentColor
import kotlin.reflect.KType

/** App-wide snackbar for short confirmations ("Added to watchlist"). */
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("No snackbar") }

/** Links on the website that open in the app (see AndroidManifest.xml). */
private const val WEB = "https://sakuratv-mu.vercel.app"

private data class Tab(val route: Any, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab(HomeRoute, "Home", Icons.Outlined.Home, Icons.Rounded.Home),
    Tab(SearchRoute(), "Explore", Icons.Outlined.Explore, Icons.Rounded.Explore),
    Tab(CommunityRoute, "Community", Icons.Outlined.Newspaper, Icons.Rounded.Newspaper),
    Tab(ProfileRoute, "Profile", Icons.Outlined.Person, Icons.Rounded.Person),
)

private val glassTabs = tabs.map { GlassTab(it.label, it.icon, it.selectedIcon) }

private fun NavBackStackEntry.isTab() = tabs.any { tab -> destination.hierarchy.any { it.hasRoute(tab.route::class) } }

// Sakura UI motion: forward/back = shared axis X (a short slide plus fade on a calm spring),
// bottom tabs = fade through (out fast, in slower with a slight scale).
private val pageSlide = SakuraMotion.spatialCalm(IntOffset.VisibilityThreshold)
private fun shift(width: Int) = (width * 0.08f).toInt()

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(): EnterTransition =
    if (initialState.isTab() && targetState.isTab()) {
        fadeIn(SakuraMotion.effects(300, 90)) + scaleIn(SakuraMotion.effects(300, 90), initialScale = 0.985f)
    } else {
        slideInHorizontally(pageSlide) { shift(it) } + fadeIn(SakuraMotion.effects(320, 40))
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(): ExitTransition =
    if (initialState.isTab() && targetState.isTab()) fadeOut(SakuraMotion.effects(120))
    else slideOutHorizontally(pageSlide) { -shift(it) } + fadeOut(SakuraMotion.effects(220))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnter(): EnterTransition =
    slideInHorizontally(pageSlide) { -shift(it) } + fadeIn(SakuraMotion.effects(320, 40))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(): ExitTransition =
    slideOutHorizontally(pageSlide) { shift(it) } + fadeOut(SakuraMotion.effects(220))

/** A destination that also exposes its animation scope for shared-element posters. */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    deepLinks: List<androidx.navigation.NavDeepLink> = emptyList(),
    typeMap: Map<KType, @JvmSuppressWildcards androidx.navigation.NavType<*>> = emptyMap(),
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) = composable<T>(typeMap = typeMap, deepLinks = deepLinks) { entry ->
    CompositionLocalProvider(LocalNavAnimatedScope provides this) { content(entry) }
}

@Composable
fun AppRoot(nav: NavHostController) {
    val container = LocalAppContainer.current
    val navigator = remember(nav) { Navigator(nav, container.anime) }
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val session by container.session.state.collectAsStateWithLifecycle()
    val playerHost = LocalPlayerHost.current
    val showBar = backStack?.isTab() ?: true

    LaunchedEffect(Unit) {
        container.session.messages.collect { snackbar.showSnackbar(it) }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barVisible = showBar && !playerHost.isInPictureInPicture
    val selectedTab = tabs.indexOfFirst { tab -> backStack?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }

    CompositionLocalProvider(
        LocalNavigator provides navigator,
        LocalSnackbar provides snackbar,
        LocalBottomBarInset provides navBottom + GlassBarHeight + GlassBarGap + 12.dp,
        LocalContentColor provides SakuraColors.TextPrimary,
    ) {
        ShimmerHost {
            Box(
                // Test tags double as resource ids, so the baseline-profile generator can find views.
                Modifier.fillMaxSize().background(SakuraColors.Canvas).semantics { testTagsAsResourceId = true },
            ) {
                Box(Modifier.fillMaxSize()) {
                SharedTransitionLayout(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                        NavHost(
                            navController = nav,
                            startDestination = HomeRoute,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = { enter() },
                            exitTransition = { exit() },
                            popEnterTransition = { popEnter() },
                            popExitTransition = { popExit() },
                        ) {
                            screen<HomeRoute> { HomeScreen() }
                            screen<SearchRoute> { e -> SearchScreen(e.toRoute()) }
                            screen<CommunityRoute> { CommunityScreen() }
                            screen<ProfileRoute> { ProfileScreen() }
                            screen<DetailRoute>(
                                deepLinks = listOf(navDeepLink { uriPattern = "$WEB/anime-detail?id={id}" }),
                            ) { e -> DetailScreen(e.toRoute()) }
                            screen<WatchRoute>(
                                deepLinks = listOf(navDeepLink { uriPattern = "$WEB/watch?id={id}&ep={ep}" }),
                            ) { e -> WatchScreen(e.toRoute()) }
                            screen<BrowseRoute> { e -> BrowseScreen(e.toRoute()) }
                            screen<VoiceArtistRoute>(
                                deepLinks = listOf(navDeepLink { uriPattern = "$WEB/voice-artist?name={name}&character={character}&anime={anime}" }),
                            ) { e -> VoiceArtistScreen(e.toRoute()) }
                            screen<PublicProfileRoute>(
                                deepLinks = listOf(navDeepLink { uriPattern = "$WEB/public-profile?username={username}" }),
                            ) { e -> PublicProfileScreen(e.toRoute()) }
                            screen<LoginRoute> { LoginScreen() }
                            screen<RegisterRoute> { RegisterScreen() }
                            screen<ForgotPasswordRoute> { ForgotPasswordScreen() }
                            screen<ResetPasswordRoute>(
                                deepLinks = listOf(navDeepLink { uriPattern = "$WEB/reset-password?token={token}" }),
                            ) { e -> ResetPasswordScreen(e.toRoute()) }
                            screen<VerifyEmailRoute>(
                                deepLinks = listOf(navDeepLink { uriPattern = "$WEB/verify-email?token={token}" }),
                            ) { e -> VerifyEmailScreen(e.toRoute()) }
                            screen<SecurityRoute> { SecurityScreen() }
                            screen<EditProfileRoute> { EditProfileScreen() }
                            screen<HelpRoute> { HelpScreen() }
                        }
                    }
                }
                }

                AnimatedVisibility(
                    visible = barVisible,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(SakuraMotion.spatialCalm(IntOffset.VisibilityThreshold)) { it } + fadeIn(SakuraMotion.effects()),
                    exit = slideOutVertically(SakuraMotion.spatialCalm(IntOffset.VisibilityThreshold)) { it } + fadeOut(SakuraMotion.effects(150)),
                ) {
                    GlassTabBar(
                        tabs = glassTabs,
                        selected = selectedTab,
                        onSelect = { navigator.tab(tabs[it].route) },
                        iconOverride = { i, on ->
                            val user = session.user
                            if (tabs[i].route == ProfileRoute && session.isLoggedIn && user != null) {
                                Avatar(user.profileImage, user.username, 24.dp, ring = on)
                                true
                            } else false
                        },
                    )
                }
                SnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                        .padding(bottom = if (barVisible) GlassBarHeight + GlassBarGap + 8.dp else 8.dp),
                )
            }
        }
    }
}

