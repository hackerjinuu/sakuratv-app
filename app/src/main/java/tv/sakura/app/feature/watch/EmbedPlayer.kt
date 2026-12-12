package tv.sakura.app.feature.watch

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import tv.sakura.app.core.network.EmbedPolicy

/**
 * The only web content in the app: the third-party video player, framed exactly
 * like the website's watch page does it (components/watch/VideoPlayerSection.jsx
 * and lib/embed.js):
 *
 * - The player URL must pass [EmbedPolicy.isSafeEmbedUrl] (https, allow-listed host).
 * - It runs in an iframe inside a tiny page we write ourselves. Every player but
 *   Zokoanime is sandboxed (scripts yes; popups, top navigation, forms and
 *   downloads no); Zokoanime refuses to run sandboxed, as on the website.
 * - The outer page can never navigate anywhere or open windows, and there is no
 *   file or content access and no cookies from the app. The only channel is a
 *   message listener given to our own page's origin, which forwards player events.
 */
class PlayerWebView(context: Context) : WebView(context) {
    /** Called on every touch-down on the player; the touch itself still goes to the page. */
    var onTouched: (() -> Unit)? = null

    /** Events from the player page: `frame-load`, and Zokoanime's postMessage events. */
    var onPlayerEvent: ((JSONObject) -> Unit)? = null

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) onTouched?.invoke()
        return super.dispatchTouchEvent(event)
    }

    /** Sends a command to the Zokoanime player (useZokoanimeBridge.js `sendCommand`). */
    fun command(message: JSONObject) {
        evaluateJavascript("window.sakuraCmd&&window.sakuraCmd(${message})", null)
    }
}

private const val SANDBOX = "allow-scripts allow-same-origin allow-presentation"
private const val ALLOW = "autoplay; encrypted-media; fullscreen; picture-in-picture"
private const val BRIDGE = "sakuraBridge"

/**
 * Our own page around the player. Like lib/embed.js, Zokoanime gets no sandbox (it refuses to
 * run in one); every other player is sandboxed. The script forwards the iframe's load event and
 * Zokoanime's messages (checked by origin, source and channel) to the app, and passes the app's
 * commands to the player.
 */
fun playerHtml(embedUrl: String, sandboxed: Boolean): String {
    val src = embedUrl.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
    val sandbox = if (sandboxed) " sandbox=\"$SANDBOX\"" else ""
    val zoko = EmbedPolicy.ZOKOANIME_ORIGIN
    return """<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<meta name="referrer" content="strict-origin-when-cross-origin">
<style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{border:0;position:fixed;inset:0;width:100vw;height:100vh;display:block}</style>
</head><body><iframe id="p" src="$src"$sandbox allow="$ALLOW" allowfullscreen referrerpolicy="strict-origin-when-cross-origin"></iframe>
<script>(function(){
var f=document.getElementById('p');
function send(o){try{if(window.$BRIDGE)$BRIDGE.postMessage(JSON.stringify(o));}catch(e){}}
f.addEventListener('load',function(){send({type:'frame-load'});});
window.addEventListener('message',function(e){
 if(e.origin!=='$zoko'||e.source!==f.contentWindow)return;
 var m=e.data;if(!m||typeof m!=='object'||m.channel!=='zokoanime')return;send(m);});
window.sakuraCmd=function(m){if(f.contentWindow){m.channel='zokoanime';f.contentWindow.postMessage(m,'$zoko');}};
})();</script></body></html>"""
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun rememberPlayerWebView(
    siteOrigin: String,
    onShowFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideFullscreen: () -> Unit,
): PlayerWebView {
    val context = LocalContext.current
    val webView = remember {
        PlayerWebView(context).apply {
            // AndroidView would give the view WRAP_CONTENT, which makes the page's height 0.
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setGeolocationEnabled(false)
            }
            // The message channel is only given to our own page's origin (the main frame),
            // never to the player's frames.
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(this, BRIDGE, setOf(siteOrigin)) { _, message, _, isMainFrame, _ ->
                    if (!isMainFrame) return@addWebMessageListener
                    val json = message.data?.takeIf { it.length < 8_192 } ?: return@addWebMessageListener
                    runCatching { JSONObject(json) }.getOrNull()?.let { onPlayerEvent?.invoke(it) }
                }
            }
            webViewClient = object : WebViewClient() {
                // The outer page is ours and never navigates away. Like the website's iframe, the
                // embed URL itself is checked before loading (EmbedPolicy); inside the iframe the
                // player may redirect or nest its own video host, so subframes are free.
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View, callback: CustomViewCallback) = onShowFullscreen(view, callback)
                override fun onHideCustomView() = onHideFullscreen()
                override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?) = false
            }
        }
    }
    DisposableEffect(webView) {
        onDispose {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }
    return webView
}

/** Loads [embedUrl] in our frame page, or blanks the player when there is none. */
fun PlayerWebView.play(embedUrl: String?, siteOrigin: String) {
    if (embedUrl != null && EmbedPolicy.isSafeEmbedUrl(embedUrl)) {
        val sandboxed = !EmbedPolicy.isZokoanimeEmbed(embedUrl)
        loadDataWithBaseURL("$siteOrigin/watch", playerHtml(embedUrl, sandboxed), "text/html", "utf-8", null)
    } else {
        loadUrl("about:blank")
    }
}

/** Hosts [webView]; it moves between layouts (inline, fullscreen, PiP) without reloading. */
@Composable
fun EmbedPlayer(webView: PlayerWebView, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { webView.also { (it.parent as? ViewGroup)?.removeView(it) } },
        modifier = modifier,
    )
}
