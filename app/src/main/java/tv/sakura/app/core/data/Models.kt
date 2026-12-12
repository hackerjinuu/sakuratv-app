package tv.sakura.app.core.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------- Anime ----------

@Immutable
@Serializable
data class Anime(
    @SerialName("_id") val id: String = "",
    val title: String = "",
    /** AniList id, when the catalogue has one. */
    @SerialName("anilist_id") @Serializable(LenientIntSerializer::class) val anilistId: Int? = null,
    /** MyAnimeList id (falls back to the AniList id for AniList-only shows). */
    @SerialName("anime_id") @Serializable(LenientIntSerializer::class) val malId: Int? = null,
    @SerialName("title_english") val titleEnglish: String? = null,
    @SerialName("title_japanese") val titleJapanese: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @Serializable(LenientStringSerializer::class) val type: String? = null,
    @Serializable(LenientIntSerializer::class) val episodes: Int? = null,
    @Serializable(LenientStringSerializer::class) val status: String? = null,
    @Serializable(LenientDoubleSerializer::class) val score: Double? = null,
    @Serializable(LenientIntSerializer::class) val rank: Int? = null,
    @Serializable(LenientIntSerializer::class) val popularity: Int? = null,
    @Serializable(LenientIntSerializer::class) val members: Int? = null,
    @Serializable(LenientStringSerializer::class) val duration: String? = null,
    @SerialName("aired_from_year") @Serializable(LenientIntSerializer::class) val year: Int? = null,
    @SerialName("aired_string") @Serializable(LenientStringSerializer::class) val airedString: String? = null,
    @Serializable(LenientStringSerializer::class) val genres: String? = null,
    @SerialName("anime_genre") @Serializable(LenientStringSerializer::class) val animeGenre: String? = null,
    @Serializable(LenientStringSerializer::class) val background: String? = null,
    @Serializable(LenientStringSerializer::class) val rating: String? = null,
    @Serializable(LenientStringSerializer::class) val source: String? = null,
    @Serializable(LenientStringSerializer::class) val studio: String? = null,
    @Serializable(LenientStringSerializer::class) val premiered: String? = null,
    @Serializable(LenientStringSerializer::class) val broadcast: String? = null,
    @Serializable(LenientIntSerializer::class) val views: Int? = null,
    @SerialName("season_number") @Serializable(LenientIntSerializer::class) val seasonNumber: Int? = null,
    @SerialName("episodes_list") val episodesList: List<Episode>? = null,
    val relatedByGenre: List<Anime>? = null,
) {
    val displayTitle: String get() = titleEnglish?.takeIf { it.isNotBlank() } ?: title
    val genreList: List<String>
        get() = genres?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    val isMovie: Boolean get() = type.equals("movie", ignoreCase = true)
    val synopsis: String? get() = background?.takeIf { it.isNotBlank() }
}

@Immutable
@Serializable
data class Episode(
    @SerialName("episode_number") @Serializable(LenientIntSerializer::class) val number: Int? = null,
    @Serializable(LenientStringSerializer::class) val title: String? = null,
    @SerialName("video_url") val videoUrl: String? = null,
    @SerialName("duration_seconds") @Serializable(LenientIntSerializer::class) val durationSeconds: Int? = null,
)

@Immutable
@Serializable
data class Character(
    val name: String = "",
    @SerialName("name_english") val nameEnglish: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    val role: String? = null,
    @SerialName("voice_actor") val voiceActor: String? = null,
    @SerialName("voice_actor_japanese") val voiceActorJapanese: String? = null,
)

@Serializable
data class Pagination(
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalResults: Int = 0,
)

@Serializable
data class AnimePage(
    val results: List<Anime> = emptyList(),
    val pagination: Pagination = Pagination(),
)

@Serializable
data class HomeDashboard(
    val trending: List<Anime> = emptyList(),
    val latest: List<Anime> = emptyList(),
    val topRated: List<Anime> = emptyList(),
    val popular: List<Anime> = emptyList(),
    val watchlist: List<String> = emptyList(),
    val favorites: List<String> = emptyList(),
)

@Serializable
data class Genre(val name: String = "", val count: Int = 0)

@Serializable
data class GenresResponse(val results: List<Genre> = emptyList())

@Serializable
data class StringListResponse(val results: List<String> = emptyList())

@Serializable
data class CharactersResponse(val characters: List<Character> = emptyList())

@Serializable
data class StreamSource(
    val id: String = "",
    val server: String = "",
    val embedUrl: String = "",
    val provider: String? = null,
    val quality: String? = null,
    /** Audio track: "dub", "sub" or "hindi" once merged (see AnimeRepository.sources). */
    val track: String? = null,
    /** The ravok.buzz "Anilut Main" server, listed first like on the website. */
    val isMain: Boolean = false,
)

@Serializable
data class StreamSourcesResponse(
    val sources: List<StreamSource> = emptyList(),
    /** Only on the backend's /anime/:id/episode/:n/sources answer. */
    val allowedHosts: List<String> = emptyList(),
)

@Serializable
data class ProgressResponse(val currentTime: Double = 0.0)

// ---------- Users and sessions ----------

/** The public user object the auth endpoints return (`publicUser` in the backend). */
@Immutable
@Serializable
data class User(
    @SerialName("id") val id: String = "",
    val username: String = "",
    val email: String? = null,
    val role: String? = null,
    val isAdmin: Boolean = false,
    val emailVerified: Boolean = false,
    val xp: Int = 0,
    val level: Int = 1,
    val badges: List<String> = emptyList(),
    val totalComments: Int = 0,
    val totalReplies: Int = 0,
    val profileImage: String? = null,
    val nameTag: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class AuthResponse(
    val success: Boolean = false,
    val message: String? = null,
    val user: User? = null,
)

@Serializable
data class MessageResponse(
    val success: Boolean = false,
    val message: String? = null,
)

@Immutable
@Serializable
data class ProfileUser(
    @SerialName("_id") val id: String = "",
    val username: String = "",
    val email: String? = null,
    val xp: Int = 0,
    val level: Int = 1,
    val badges: List<String> = emptyList(),
    val claimableBadges: List<String> = emptyList(),
    val nameTag: String? = null,
    val profileImage: String? = null,
    val isEmailVerified: Boolean = false,
    val totalComments: Int = 0,
    val totalReplies: Int = 0,
    val createdAt: String? = null,
    val stats: ProfileStats = ProfileStats(),
)

@Serializable
data class ProfileStats(val totalMinutes: Int = 0, val totalEpisodes: Int = 0)

@Immutable
@Serializable
data class Milestone(
    val name: String = "",
    val threshold: Int = 0,
    val icon: String = "",
    val requirement: String = "",
    val tag: String = "",
)

@Serializable
data class MilestoneData(
    val milestones: List<Milestone> = emptyList(),
    val earnedBadges: List<String> = emptyList(),
)

object AnimeRefSerializer : IdOrObjectSerializer<Anime>(Anime.serializer())

@Immutable
@Serializable
data class ActivityComment(
    @SerialName("_id") val id: String = "",
    val content: String = "",
    @Serializable(AnimeRefSerializer::class) val animeId: Anime? = null,
    val episodeNumber: Int? = null,
    val createdAt: String? = null,
)

@Immutable
@Serializable
data class WatchEvent(
    @SerialName("_id") val id: String = "",
    @Serializable(AnimeRefSerializer::class) val animeId: Anime? = null,
    val episodeNumber: Int = 1,
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val progress: Double = 0.0,
    val updatedAt: String? = null,
)

@Serializable
data class FullProfile(
    val profile: ProfileUser = ProfileUser(),
    val watchlist: List<Anime> = emptyList(),
    val favorites: List<Anime> = emptyList(),
    val activity: List<ActivityComment> = emptyList(),
    val recentlyWatched: List<WatchEvent> = emptyList(),
    val milestoneData: MilestoneData = MilestoneData(),
)

@Serializable
data class HistoryResponse(val history: List<WatchEvent> = emptyList())

@Serializable
data class ListToggleResponse(val success: Boolean = false, val anime: Anime? = null)

@Serializable
data class ProfileImagesResponse(val images: List<String> = emptyList())

@Serializable
data class UpdatedUserResponse(val success: Boolean = false, val message: String? = null)

// ---------- Comments and votes ----------

@Immutable
@Serializable
data class CommentUser(
    @SerialName("_id") val id: String = "",
    val username: String = "Unknown user",
    val profileImage: String? = null,
    val role: String? = null,
    val nameTag: String? = null,
)

object CommentUserSerializer : IdOrObjectSerializer<CommentUser>(CommentUser.serializer())

@Immutable
@Serializable
data class Reply(
    @SerialName("_id") val id: String = "",
    @Serializable(CommentUserSerializer::class) val userId: CommentUser? = null,
    val content: String = "",
    val likes: List<String> = emptyList(),
    val isSpoiler: Boolean = false,
    val createdAt: String? = null,
)

@Immutable
@Serializable
data class Comment(
    @SerialName("_id") val id: String = "",
    @Serializable(CommentUserSerializer::class) val userId: CommentUser? = null,
    val content: String = "",
    val likes: List<String> = emptyList(),
    val replies: List<Reply> = emptyList(),
    val isSpoiler: Boolean = false,
    val createdAt: String? = null,
)

@Serializable
data class CommentsResponse(val comments: List<Comment> = emptyList())

@Serializable
data class CommentResponse(val comment: Comment? = null)

@Serializable
data class LikeResponse(val likes: Int = 0)

@Serializable
data class VoteCounts(val bad: Int = 0, val good: Int = 0, val excellent: Int = 0, val total: Int = 0)

@Serializable
data class VotesResponse(val voteCounts: VoteCounts = VoteCounts(), val userVote: String? = null)

// ---------- Community ----------

@Immutable
@Serializable
data class Article(
    @SerialName("_id") val id: String = "",
    val title: String = "",
    val category: String? = null,
    val imageUrl: String? = null,
    val summary: String? = null,
    val authorName: String? = null,
    val createdAt: String? = null,
    val source: String? = null,
)

@Serializable
data class News(val mainArticle: Article? = null, val articles: List<Article> = emptyList())

@Immutable
@Serializable
data class TopComment(
    val user: String = "",
    val avatarUrl: String? = null,
    val comment: String = "",
    val likes: Int = 0,
    val article: String = "",
    val createdAt: String? = null,
)

@Immutable
@Serializable
data class UpcomingAnime(
    @SerialName("_id") val id: String = "",
    val title: String = "",
    val releaseDate: String? = null,
    val imageUrl: String? = null,
    val synopsis: String? = null,
    val studio: String? = null,
    val genres: String? = null,
)

@Immutable
@Serializable
data class SiteUpdate(
    @SerialName("_id") val id: String = "",
    val version: String = "",
    val change: String = "",
    val date: String? = null,
)

@Serializable
data class CommunityDashboard(
    val news: News = News(),
    val topComment: TopComment? = null,
    val upcomingAnime: List<UpcomingAnime> = emptyList(),
    val siteUpdates: List<SiteUpdate> = emptyList(),
)

@Immutable
@Serializable
data class Review(
    @SerialName("_id") val id: String = "",
    @Serializable(CommentUserSerializer::class) val userId: CommentUser? = null,
    @Serializable(AnimeRefSerializer::class) val animeId: Anime? = null,
    val rating: Int = 0,
    val reviewText: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class ReviewsResponse(val reviews: List<Review> = emptyList())

// ---------- Help ----------

@Immutable
@Serializable
data class Ticket(
    @SerialName("_id") val id: String = "",
    val ticketId: String? = null,
    val subject: String = "",
    val description: String = "",
    val status: String = "Open",
    val createdAt: String? = null,
)

@Serializable
data class TicketsResponse(val tickets: List<Ticket> = emptyList())

// ---------- Public profiles and voice artists ----------

@Serializable
data class LevelInfo(val name: String = "", val value: String = "", val icon: String = "")

@Serializable
data class PublicUserProfile(
    val name: String = "",
    val avatar: String? = null,
    val joined: String? = null,
    val power: Int = 0,
    val currentLevelIndex: Int = 0,
    val levels: List<LevelInfo> = emptyList(),
)

@Immutable
@Serializable
data class PublicActivity(val id: String = "", val text: String = "", val time: String? = null)

@Serializable
data class PublicProfileResponse(
    val userProfile: PublicUserProfile = PublicUserProfile(),
    val watchList: List<Anime> = emptyList(),
    val favoritesList: List<Anime> = emptyList(),
    val activities: List<PublicActivity> = emptyList(),
)

@Serializable
data class VoiceArtist(
    val name: String = "",
    @SerialName("name_japanese") val nameJapanese: String? = null,
    @SerialName("total_characters") val totalCharacters: Int = 0,
)

@Immutable
@Serializable
data class VoicedCharacter(
    @SerialName("character_name") val characterName: String = "",
    @SerialName("character_name_japanese") val characterNameJapanese: String? = null,
    @SerialName("character_image") val characterImage: String? = null,
    @SerialName("character_role") val characterRole: String? = null,
    @SerialName("character_description") val characterDescription: String? = null,
    @SerialName("anime_id") val animeId: String = "",
    @SerialName("anime_title") val animeTitle: String? = null,
    @SerialName("anime_image") val animeImage: String? = null,
    @SerialName("anime_type") val animeType: String? = null,
    @SerialName("anime_score") @Serializable(LenientDoubleSerializer::class) val animeScore: Double? = null,
)

@Serializable
data class VoiceArtistResponse(
    val voiceArtist: VoiceArtist = VoiceArtist(),
    val characters: List<VoicedCharacter> = emptyList(),
)
