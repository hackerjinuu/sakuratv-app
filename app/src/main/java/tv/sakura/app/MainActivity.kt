package tv.sakura.app

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import coil3.imageLoader
import coil3.request.ImageRequest
import tv.sakura.app.core.AppContainer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import tv.sakura.app.ui.components.IntroOverlay
import tv.sakura.app.ui.theme.LocalReduceMotion
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.compose.rememberNavController
import tv.sakura.app.core.LocalAppContainer
import tv.sakura.app.core.LocalPlayerHost
import tv.sakura.app.core.PlayerHost
import tv.sakura.app.navigation.AppRoot
import tv.sakura.app.ui.theme.SakuraTheme

class MainActivity : ComponentActivity(), PlayerHost {

    private var inPip by mutableStateOf(false)
    private var pipEnabled = false

    override val isInPictureInPicture: Boolean get() = inPip

    private val pipListener = Consumer<PictureInPictureModeChangedInfo> { info ->
        inPip = info.isInPictureInPictureMode
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestHighestRefreshRate()
        addOnPictureInPictureModeChangedListener(pipListener)
        val container = (application as SakuraApp).container
        // The logo intro plays on a cold start from the launcher, not when a link opens a page.
        val playIntro = savedInstanceState == null && intent?.data == null
        // Fetch Home's data (and its first posters) while the intro plays; Home then finds it cached.
        if (playIntro) lifecycleScope.launch { prefetchHome(container) }

        setContent {
            val nav = rememberNavController()
            // Links tapped while the app is already open (launchMode singleTask).
            DisposableEffect(nav) {
                val listener = Consumer<android.content.Intent> { nav.handleDeepLink(it) }
                addOnNewIntentListener(listener)
                onDispose { removeOnNewIntentListener(listener) }
            }
            CompositionLocalProvider(
                LocalAppContainer provides container,
                LocalPlayerHost provides this,
            ) {
                SakuraTheme {
                    val reduceMotion = LocalReduceMotion.current
                    var intro by rememberSaveable { mutableStateOf(playIntro && !reduceMotion) }
                    // While the intro plays the app is not composed yet; it is added in the intro's pause.
                    var showApp by rememberSaveable { mutableStateOf(!intro) }
                    Box(Modifier.fillMaxSize()) {
                        if (showApp) AppRoot(nav)
                        if (intro) IntroOverlay(onRevealApp = { showApp = true }, onFinished = { intro = false })
                    }
                }
            }
        }
    }

    // ---- PlayerHost ----

    private fun pipParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(pipEnabled).setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    override fun setPipEnabled(enabled: Boolean) {
        pipEnabled = enabled
        if (packageManager.hasSystemFeature("android.software.picture_in_picture")) {
            runCatching { setPictureInPictureParams(pipParams()) }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Android 12+ enters PiP on its own (setAutoEnterEnabled).
        if (pipEnabled && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            runCatching { enterPictureInPictureMode(pipParams()) }
        }
    }

    override fun setFullscreen(fullscreen: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onDestroy() {
        removeOnPictureInPictureModeChangedListener(pipListener)
        super.onDestroy()
    }

    /**
     * Ask for the display's fastest mode at the current resolution, so 90/120 Hz phones
     * don't sit at 60 Hz. The system can still lower it to save power.
     */
    private fun requestHighestRefreshRate() {
        val d = (if (android.os.Build.VERSION.SDK_INT >= 30) display else null)
            ?: @Suppress("DEPRECATION") windowManager.defaultDisplay
            ?: return
        val current = d.mode
        val best = d.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        if (best.modeId != current.modeId) {
            window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
        }
    }

    private suspend fun prefetchHome(container: AppContainer) {
        val home = container.anime.home().getOrNull() ?: return
        val loader = imageLoader
        (home.trending.take(6) + home.popular.take(4))
            .mapNotNull { it.imageUrl }
            .forEach { url -> loader.enqueue(ImageRequest.Builder(this).data(url).build()) }
    }
}
