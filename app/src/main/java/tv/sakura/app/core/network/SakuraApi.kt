package tv.sakura.app.core.network

import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import tv.sakura.app.core.data.AnimePage
import tv.sakura.app.core.data.AuthResponse
import tv.sakura.app.core.data.CharactersResponse
import tv.sakura.app.core.data.CommentResponse
import tv.sakura.app.core.data.CommentsResponse
import tv.sakura.app.core.data.FullProfile
import tv.sakura.app.core.data.GenresResponse
import tv.sakura.app.core.data.HistoryResponse
import tv.sakura.app.core.data.LikeResponse
import tv.sakura.app.core.data.ListToggleResponse
import tv.sakura.app.core.data.MessageResponse
import tv.sakura.app.core.data.ProfileImagesResponse
import tv.sakura.app.core.data.ProgressResponse
import tv.sakura.app.core.data.PublicProfileResponse
import tv.sakura.app.core.data.ReviewsResponse
import tv.sakura.app.core.data.StreamSourcesResponse
import tv.sakura.app.core.data.StringListResponse
import tv.sakura.app.core.data.TicketsResponse
import tv.sakura.app.core.data.VoiceArtistResponse
import tv.sakura.app.core.data.VotesResponse
import tv.sakura.app.core.data.Anime

/**
 * The SakuraTV API, reached through the website (`<site>/api/...`) exactly like
 * the browser does, so the login cookies are the site's own.
 */
interface SakuraApi {

    // ---- Catalogue ----
    /** Base64-wrapped or plain JSON; see [DashboardDecoder]. */
    @GET("api/home/dashboard")
    suspend fun homeDashboard(): ResponseBody

    @GET("api/anime/{list}")
    suspend fun animeList(
        @Path("list") list: String,
        @Query("page") page: Int,
        @Query("limit") limit: Int,
    ): AnimePage

    @GET("api/anime/search")
    suspend fun search(@QueryMap params: Map<String, String>): AnimePage

    @GET("api/anime/genres")
    suspend fun genres(): GenresResponse

    @GET("api/anime/anime-genres")
    suspend fun animeGenres(): StringListResponse

    @GET("api/anime/{id}")
    suspend fun anime(@Path("id") id: String): Anime

    @GET("api/anime/{id}/characters")
    suspend fun characters(@Path("id") id: String): CharactersResponse

    /** Episode players the backend knows about (Zokoanime and uploaded videos). */
    @GET("api/anime/{id}/episode/{ep}/sources")
    suspend fun episodeSources(@Path("id") id: String, @Path("ep") episode: Int): StreamSourcesResponse

    @GET("api/user/progress/anime/{id}/episode/{ep}")
    suspend fun progress(@Path("id") id: String, @Path("ep") episode: Int): ProgressResponse

    @POST("api/user/progress/anime/{id}/episode/{ep}")
    suspend fun saveProgress(@Path("id") id: String, @Path("ep") episode: Int, @Body body: JsonObject): MessageResponse

    /** Episode players found by the website (Anilut), same as the watch page. */
    @GET("stream-sources")
    suspend fun streamSources(
        @Query("title") title: String,
        @Query("episode") episode: Int,
        @Query("season") season: Int,
        @Query("kind") kind: String,
    ): StreamSourcesResponse

    // ---- Auth ----
    @POST("api/auth/login")
    suspend fun login(@Body body: JsonObject): AuthResponse

    @POST("api/auth/register")
    suspend fun register(@Body body: JsonObject): AuthResponse

    @POST("api/auth/logout")
    suspend fun logout(): MessageResponse

    @POST("api/auth/logout-all")
    suspend fun logoutAll(): MessageResponse

    @GET("api/auth/me")
    suspend fun me(): AuthResponse

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body body: JsonObject): MessageResponse

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body body: JsonObject): MessageResponse

    @POST("api/auth/verify-email")
    suspend fun verifyEmail(@Body body: JsonObject): MessageResponse

    @POST("api/auth/resend-verification")
    suspend fun resendVerification(): MessageResponse

    @PUT("api/auth/change-password")
    suspend fun changePassword(@Body body: JsonObject): MessageResponse

    // ---- User ----
    @GET("api/user/full-profile")
    suspend fun fullProfile(): FullProfile

    @POST("api/user/watchlist")
    suspend fun addToWatchlist(@Body body: JsonObject): ListToggleResponse

    @DELETE("api/user/watchlist/{id}")
    suspend fun removeFromWatchlist(@Path("id") animeId: String): MessageResponse

    @POST("api/user/favorites")
    suspend fun addToFavorites(@Body body: JsonObject): ListToggleResponse

    @DELETE("api/user/favorites/{id}")
    suspend fun removeFromFavorites(@Path("id") animeId: String): MessageResponse

    @GET("api/user/history")
    suspend fun history(@Query("limit") limit: Int = 20): HistoryResponse

    @POST("api/user/history")
    suspend fun recordHistory(@Body body: JsonObject): MessageResponse

    @POST("api/user/rewards/claim")
    suspend fun claimReward(@Body body: JsonObject): MessageResponse

    @PUT("api/user/profile/tag")
    suspend fun setNameTag(@Body body: JsonObject): MessageResponse

    @GET("api/user/profile-images")
    suspend fun profileImages(): ProfileImagesResponse

    @PUT("api/user/profile")
    suspend fun updateProfile(@Body body: JsonObject): MessageResponse

    @GET("api/users/profile/{username}")
    suspend fun publicProfile(@Path("username") username: String): PublicProfileResponse

    // ---- Comments and votes ----
    @GET("api/anime/{id}/episode/{ep}/comments")
    suspend fun comments(@Path("id") animeId: String, @Path("ep") episode: Int): CommentsResponse

    @POST("api/anime/{id}/episode/{ep}/comments")
    suspend fun postComment(@Path("id") animeId: String, @Path("ep") episode: Int, @Body body: JsonObject): CommentResponse

    @POST("api/comments/{id}/replies")
    suspend fun postReply(@Path("id") commentId: String, @Body body: JsonObject): CommentResponse

    @POST("api/comments/{id}/like")
    suspend fun likeComment(@Path("id") commentId: String): LikeResponse

    @POST("api/comments/{id}/replies/{replyId}/like")
    suspend fun likeReply(@Path("id") commentId: String, @Path("replyId") replyId: String): LikeResponse

    @GET("api/votes/anime/{id}")
    suspend fun votes(@Path("id") animeId: String): VotesResponse

    @POST("api/votes/anime/{id}")
    suspend fun vote(@Path("id") animeId: String, @Body body: JsonObject): MessageResponse

    // ---- Community, help, voice artists ----
    @GET("api/community/dashboard")
    suspend fun communityDashboard(): ResponseBody

    @GET("api/reviews/anime/recent")
    suspend fun recentReviews(@Query("limit") limit: Int = 10): ReviewsResponse

    @POST("api/support/tickets")
    suspend fun createTicket(@Body body: JsonObject): MessageResponse

    @GET("api/support/my-tickets")
    suspend fun myTickets(): TicketsResponse

    @GET("api/voice-artists/{name}")
    suspend fun voiceArtist(@Path("name") name: String): VoiceArtistResponse
}
