package tv.sakura.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import tv.sakura.app.R
import tv.sakura.app.SakuraApp
import tv.sakura.app.core.anilist.AlAiring
import tv.sakura.app.core.anilist.aniListIdFor
import tv.sakura.app.core.data.Anime
import java.util.concurrent.TimeUnit

/**
 * "New episode" notifications for shows in My List. Every few hours a background job asks
 * AniList which of those shows aired an episode since the last check, and posts one
 * notification per episode that opens it in the app.
 */
object EpisodeAlerts {
    const val CHANNEL = "new_episodes"
    private const val WORK = "new-episode-alerts"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<NewEpisodeWorker>(3, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "New episodes", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When a show in your list airs a new episode"
                }
            )
        }
    }

    fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    @android.annotation.SuppressLint("MissingPermission") // checked by canPost
    fun post(context: Context, siteUrl: String, anime: Anime, airing: AlAiring, cover: Bitmap?) {
        if (!canPost(context)) return
        ensureChannel(context)
        val link = Uri.parse("${siteUrl.trimEnd('/')}/watch?id=${anime.id}&ep=${airing.episode}")
        val open = PendingIntent.getActivity(
            context,
            (anime.id + airing.episode).hashCode(),
            Intent(Intent.ACTION_VIEW, link).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sakura)
            .setColor(0xFFE50914.toInt())
            .setContentTitle(anime.displayTitle)
            .setContentText("Episode ${airing.episode} just aired")
            .setLargeIcon(cover)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()
        NotificationManagerCompat.from(context).notify((anime.id + "#" + airing.episode).hashCode(), notification)
    }
}

class NewEpisodeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SakuraApp
        val container = app.container
        val prefs = app.getSharedPreferences("episode_alerts", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis() / 1000
        val last = prefs.getLong("lastCheck", 0L)
        // First run: start counting from now instead of announcing old episodes.
        if (last == 0L || !container.session.isLoggedIn() || !EpisodeAlerts.canPost(app)) {
            prefs.edit().putLong("lastCheck", now).apply()
            return Result.success()
        }
        val watchlist = container.session.refreshProfile().getOrNull()?.watchlist ?: return Result.retry()
        val byAniList = HashMap<Int, Anime>()
        for (anime in watchlist.take(80)) {
            runCatching { container.aniListIdFor(anime) }.getOrNull()?.let { byAniList[it] = anime }
        }
        if (byAniList.isNotEmpty()) {
            val from = maxOf(last, now - 2 * 24 * 3600)
            val aired = runCatching { container.aniList.airingBetween(from, now, byAniList.keys.toList()) }
                .getOrElse { return Result.retry() }
            for (episode in aired.take(10)) {
                val anime = byAniList[episode.media.id] ?: continue
                val cover = loadBitmap(episode.media.coverImage?.large ?: anime.imageUrl)
                EpisodeAlerts.post(app, container.siteUrl.toString(), anime, episode, cover)
            }
        }
        prefs.edit().putLong("lastCheck", now).apply()
        return Result.success()
    }

    private suspend fun loadBitmap(url: String?): Bitmap? {
        url ?: return null
        val request = ImageRequest.Builder(applicationContext).data(url).size(256).allowHardware(false).build()
        return runCatching { applicationContext.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
    }
}
