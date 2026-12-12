package tv.sakura.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.launch
import tv.sakura.app.core.AppContainer

class SakuraApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Lets chrome://inspect attach to the player WebView in debug builds only.
        if (BuildConfig.DEBUG) android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        container = AppContainer(this)
        // New-episode alerts for My List, and the hourly "Airing today" widget refresh.
        tv.sakura.app.notify.EpisodeAlerts.ensureChannel(this)
        tv.sakura.app.notify.EpisodeAlerts.schedule(this)
        tv.sakura.app.widget.AiringWidgetWorker.schedule(this)
        // Confirm a remembered login is still valid and load lists in the background.
        if (container.session.isLoggedInNow) {
            container.appScope.launch { container.session.refreshProfile() }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.imageClient })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .crossfade(tv.sakura.app.ui.theme.SakuraMotion.ImageCrossfadeMs)
            .build()
}
