package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.NightCardElevated
import kotlin.math.roundToInt

private class MoonightYouTubeBridge(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onStateChange: (Boolean) -> Unit
) {
    @JavascriptInterface
    fun onPlayerReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onPlayerState(stateCode: Int) {
        // 1 = PLAYING, 3 = BUFFERING -> treat 1 as playing, 0(ENDED)/2(PAUSED) as not playing
        mainHandler.post {
            when (stateCode) {
                1 -> onStateChange(true)
                0, 2 -> onStateChange(false)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeEmbedPlayer(
    videoId: String,
    volume: Float,
    stopAllNonce: Int,
    onPlaybackChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnPlaybackChanged by rememberUpdatedState(onPlaybackChanged)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPlayerReady by remember { mutableStateOf(false) }

    val safeVideoId = remember(videoId) {
        videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
    }

    LaunchedEffect(safeVideoId, isPlayerReady) {
        val wv = webViewRef
        if (wv != null && isPlayerReady && safeVideoId.isNotEmpty()) {
            wv.evaluateJavascript("window.moonightLoadVideo('$safeVideoId');", null)
        }
    }

    LaunchedEffect(volume, isPlayerReady) {
        val wv = webViewRef
        if (wv != null && isPlayerReady) {
            val pct = (volume * 100f).roundToInt().coerceIn(0, 100)
            wv.evaluateJavascript("window.moonightSetVolume($pct);", null)
        }
    }

    LaunchedEffect(stopAllNonce) {
        if (stopAllNonce > 0) {
            webViewRef?.evaluateJavascript("window.moonightStopVideo();", null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                try {
                    wv.evaluateJavascript("window.moonightStopVideo();", null)
                    wv.removeJavascriptInterface("MoonightBridge")
                    wv.stopLoading()
                    wv.destroy()
                } catch (_: Exception) {
                }
            }
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(18.dp))
            .background(NightCardElevated)
            .testTag("youtube_embed_player")
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val handler = Handler(Looper.getMainLooper())
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    addJavascriptInterface(
                        MoonightYouTubeBridge(
                            mainHandler = handler,
                            onReady = {
                                isPlayerReady = true
                            },
                            onStateChange = { playing ->
                                latestOnPlaybackChanged(playing)
                            }
                        ),
                        "MoonightBridge"
                    )
                    loadDataWithBaseURL(
                        "https://www.youtube.com",
                        buildYouTubeIframeHtml(safeVideoId),
                        "text/html",
                        "UTF-8",
                        null
                    )
                    webViewRef = this
                }
            }
        )
    }
}

private fun buildYouTubeIframeHtml(initialVideoId: String): String {
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <style>
                html, body {
                    margin: 0;
                    padding: 0;
                    width: 100%;
                    height: 100%;
                    background-color: #0B1026;
                    overflow: hidden;
                }
                #player {
                    width: 100%;
                    height: 100%;
                }
            </style>
        </head>
        <body>
            <div id="player"></div>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
                var ytPlayer = null;
                var pendingVideoId = '$initialVideoId';
                function onYouTubeIframeAPIReady() {
                    ytPlayer = new YT.Player('player', {
                        width: '100%',
                        height: '100%',
                        videoId: pendingVideoId,
                        playerVars: {
                            'autoplay': 1,
                            'playsinline': 1,
                            'rel': 0,
                            'modestbranding': 1,
                            'origin': 'https://www.youtube.com'
                        },
                        events: {
                            'onReady': function(event) {
                                if (window.MoonightBridge) {
                                    window.MoonightBridge.onPlayerReady();
                                }
                                event.target.playVideo();
                            },
                            'onStateChange': function(event) {
                                if (window.MoonightBridge) {
                                    window.MoonightBridge.onPlayerState(event.data);
                                }
                            }
                        }
                    });
                }
                window.moonightLoadVideo = function(vid) {
                    pendingVideoId = vid;
                    if (ytPlayer && typeof ytPlayer.loadVideoById === 'function') {
                        ytPlayer.loadVideoById(vid);
                    }
                };
                window.moonightStopVideo = function() {
                    if (ytPlayer && typeof ytPlayer.pauseVideo === 'function') {
                        ytPlayer.pauseVideo();
                    }
                };
                window.moonightSetVolume = function(pct) {
                    if (ytPlayer && typeof ytPlayer.setVolume === 'function') {
                        ytPlayer.setVolume(pct);
                    }
                };
            </script>
        </body>
        </html>
    """.trimIndent()
}
