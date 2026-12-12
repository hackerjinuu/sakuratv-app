package tv.sakura.app.navigation

import kotlinx.serialization.Serializable

// Top-level tabs
@Serializable data object HomeRoute
@Serializable data class SearchRoute(val query: String = "", val genre: String = "")
@Serializable data object CommunityRoute
@Serializable data object ProfileRoute

// Anime
@Serializable data class DetailRoute(val id: String, val shared: String = "")
@Serializable data class WatchRoute(val id: String, val ep: Int = 0)
@Serializable data class BrowseRoute(val list: String, val title: String)
@Serializable data class VoiceArtistRoute(val name: String, val character: String = "", val anime: String = "")
@Serializable data class PublicProfileRoute(val username: String)

// Account
@Serializable data object LoginRoute
@Serializable data object RegisterRoute
@Serializable data object ForgotPasswordRoute
@Serializable data class ResetPasswordRoute(val token: String = "")
@Serializable data class VerifyEmailRoute(val token: String = "")
@Serializable data object SecurityRoute
@Serializable data object EditProfileRoute

// Help
@Serializable data object HelpRoute
