package tv.sakura.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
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
import tv.sakura.app.MainActivity
import tv.sakura.app.R
import tv.sakura.app.SakuraApp
import tv.sakura.app.core.anilist.ourIdForAniList
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private val Canvas = Color(0xFF0B0B0B)
private val Surface = Color(0xFF18181B)
private val Red = Color(0xFFE50914)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextMuted = Color(0xFF8A8A93)

private class AiringItem(val title: String, val episode: Int, val airingAt: Long, val cover: Bitmap?, val ourId: String?)

/**
 * Home-screen widget: the most popular episodes airing today, with their air time.
 * Shows you have opened in the app come first, and open their page when tapped.
 */
class AiringWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = runCatching { loadAiringToday(context) }.getOrDefault(emptyList())
        provideContent { WidgetBody(context, items) }
    }

    private suspend fun loadAiringToday(context: Context): List<AiringItem> {
        val container = (context.applicationContext as SakuraApp).container
        val day = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val from = day.timeInMillis / 1000
        val to = from + 24 * 3600
        val all = container.aniList.airingBetween(from, to).filter { !it.media.isAdult }
        val picked = all
            .sortedWith(compareByDescending<tv.sakura.app.core.anilist.AlAiring> { container.ourIdForAniList(it.media.id) != null }
                .thenByDescending { it.media.popularity })
            .distinctBy { it.media.id }
            .take(4)
            .sortedBy { it.airingAt }
        return picked.map { a ->
            val request = ImageRequest.Builder(context).data(a.media.coverImage?.large).size(144).allowHardware(false).build()
            val cover = runCatching { context.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
            AiringItem(a.media.title.best, a.episode, a.airingAt, cover, container.ourIdForAniList(a.media.id))
        }
    }
}

@Composable
private fun WidgetBody(context: Context, items: List<AiringItem>) {
    val openApp = actionStartActivity(Intent(context, MainActivity::class.java))
    Column(
        GlanceModifier.fillMaxSize().background(Canvas).cornerRadius(24.dp).padding(14.dp),
    ) {
        Row(GlanceModifier.fillMaxWidth().clickable(openApp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                ImageProvider(R.drawable.ic_stat_sakura),
                contentDescription = null,
                colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(Red)),
                modifier = GlanceModifier.size(16.dp),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text("Airing today", style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 15.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.defaultWeight())
            Text(
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()),
                style = TextStyle(color = ColorProvider(TextMuted), fontSize = 12.sp),
            )
        }
        Spacer(GlanceModifier.height(10.dp))
        if (items.isEmpty()) {
            Text("Nothing to show yet. Check your connection.", style = TextStyle(color = ColorProvider(TextMuted), fontSize = 13.sp))
        } else {
            Row(GlanceModifier.fillMaxWidth()) {
                items.forEachIndexed { i, item ->
                    if (i > 0) Spacer(GlanceModifier.width(8.dp))
                    val action = item.ourId?.let {
                        actionStartActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("${tv.sakura.app.BuildConfig.SITE_URL}/anime-detail?id=$it"))
                                .setPackage(context.packageName)
                        )
                    } ?: openApp
                    Column(GlanceModifier.defaultWeight().clickable(action)) {
                        Box(GlanceModifier.fillMaxWidth().height(96.dp).cornerRadius(10.dp).background(Surface)) {
                            if (item.cover != null) {
                                Image(
                                    ImageProvider(item.cover),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = GlanceModifier.fillMaxSize().cornerRadius(10.dp),
                                )
                            }
                        }
                        Spacer(GlanceModifier.height(4.dp))
                        Text(item.title, maxLines = 1, style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 12.sp, fontWeight = FontWeight.Medium))
                        val now = System.currentTimeMillis() / 1000
                        val time = if (item.airingAt <= now) "Aired" else SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(item.airingAt * 1000))
                        Text(
                            "EP ${item.episode} · $time",
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(if (item.airingAt <= now) TextMuted else Red), fontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }
}

class AiringWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AiringWidget()
}

/** Refreshes the widget every hour so times and "Aired" stay right. */
class AiringWidgetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AiringWidget().updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<AiringWidgetWorker>(1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("airing-widget", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
