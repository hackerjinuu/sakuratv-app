package tv.sakura.app.core

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import tv.sakura.app.BuildConfig
import tv.sakura.app.core.data.AnimeRepository
import tv.sakura.app.core.network.AppJson
import tv.sakura.app.core.network.KeystoreCookieStorage
import tv.sakura.app.core.network.PersistentCookieJar
import tv.sakura.app.core.network.SakuraApi
import tv.sakura.app.core.network.SessionInterceptor
import tv.sakura.app.core.network.SessionSignals
import tv.sakura.app.core.session.SessionManager
import java.util.concurrent.TimeUnit

/** The app's shared objects, created once in [tv.sakura.app.SakuraApp]. */
class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val siteUrl = BuildConfig.SITE_URL.toHttpUrl()
    val cookieJar = PersistentCookieJar(KeystoreCookieStorage(app))

    private val signals = object : SessionSignals {
        override fun isLoggedIn() = session.isLoggedIn()
        override fun onSessionEnded(code: String?) = session.onSessionEnded(code)
    }

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
        }
        .addInterceptor(SessionInterceptor(cookieJar, siteUrl, signals))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    val api: SakuraApi = Retrofit.Builder()
        .baseUrl(siteUrl)
        .client(okHttp)
        .addConverterFactory(AppJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(SakuraApi::class.java)

    val session = SessionManager(app, api, cookieJar, appScope)
    val anime = AnimeRepository(api)

    /** Auto Play / Auto Next / Auto Skip, kept between watch sessions. */
    val playerPrefs: android.content.SharedPreferences = app.getSharedPreferences("player", android.content.Context.MODE_PRIVATE)

    /** Images don't need cookies or the session logic. */
    val imageClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** AniList's public API (banners, airing times). Uses the cookie-free client. */
    val aniList = tv.sakura.app.core.anilist.AniListClient(imageClient)

    /** Our anime id → AniList id, remembered so background jobs don't look it up again. */
    val aniListIds: android.content.SharedPreferences = app.getSharedPreferences("anilist_ids", android.content.Context.MODE_PRIVATE)

    fun siteLink(path: String): String = siteUrl.resolve(path).toString()

    private companion object {
        val USER_AGENT = "SakuraTV-Android/${BuildConfig.VERSION_NAME}"
    }
}
