package tv.sakura.app.core

import androidx.compose.runtime.staticCompositionLocalOf

/** Window-level controls the player needs from the activity: fullscreen and picture-in-picture. */
interface PlayerHost {
    val isInPictureInPicture: Boolean
    /** While true, leaving the app shrinks the video into a floating window. */
    fun setPipEnabled(enabled: Boolean)
    fun setFullscreen(fullscreen: Boolean)
}

val LocalPlayerHost = staticCompositionLocalOf<PlayerHost> {
    object : PlayerHost {
        override val isInPictureInPicture = false
        override fun setPipEnabled(enabled: Boolean) {}
        override fun setFullscreen(fullscreen: Boolean) {}
    }
}
