package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.theme.CreamText
import com.example.ui.theme.CreamTextMuted
import com.example.ui.theme.MoonPurpleAccent
import com.example.ui.theme.MoonPurpleSoft
import com.example.ui.theme.NightCardElevated
import com.example.ui.theme.NightDeepTop
import com.example.ui.theme.SleepAmber
import kotlin.math.roundToInt

private const val EMBED_ORIGIN = "https://com.kelompok2.moonight"
private const val EMBED_BASE_URL = "$EMBED_ORIGIN/"

private class MoonightYouTubeBridge(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onStateChange: (Boolean) -> Unit,
    private val onError: (Int) -> Unit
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

    @JavascriptInterface
    fun onPlayerError(errorCode: Int) {
        mainHandler.post {
            onStateChange(false)
            onError(errorCode)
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
    val context = LocalContext.current
    val latestOnPlaybackChanged by rememberUpdatedState(onPlaybackChanged)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPlayerReady by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var errorCode by remember { mutableStateOf<Int?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val safeVideoId = remember(videoId) {
        videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
    }
    var loadedVideoId by remember { mutableStateOf(safeVideoId) }

    LaunchedEffect(safeVideoId, isPlayerReady) {
        val wv = webViewRef
        if (wv != null && safeVideoId.isNotEmpty() && safeVideoId != loadedVideoId) {
            errorCode = null
            loadedVideoId = safeVideoId
            if (isPlayerReady) {
                isLoading = false
                wv.evaluateJavascript("window.moonightLoadVideo('$safeVideoId');", null)
            } else {
                isLoading = true
                wv.loadDataWithBaseURL(
                    EMBED_BASE_URL,
                    buildYouTubeIframeHtml(safeVideoId),
                    "text/html",
                    "UTF-8",
                    EMBED_BASE_URL
                )
            }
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

    LaunchedEffect(reloadNonce) {
        if (reloadNonce > 0 && safeVideoId.isNotEmpty()) {
            errorCode = null
            isLoading = true
            isPlayerReady = false
            loadedVideoId = safeVideoId
            webViewRef?.loadDataWithBaseURL(
                EMBED_BASE_URL,
                buildYouTubeIframeHtml(safeVideoId),
                "text/html",
                "UTF-8",
                EMBED_BASE_URL
            )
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

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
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
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        setBackgroundColor(android.graphics.Color.parseColor("#0B1026"))

                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                if (!request.isForMainFrame) return false
                                val host = uri.host.orEmpty().lowercase()
                                if (host == "com.kelompok2.moonight") return false
                                openExternalYouTube(ctx, uri)
                                return true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    errorCode = error?.errorCode ?: -1
                                    latestOnPlaybackChanged(false)
                                }
                            }
                        }

                        addJavascriptInterface(
                            MoonightYouTubeBridge(
                                mainHandler = handler,
                                onReady = {
                                    isLoading = false
                                    isPlayerReady = true
                                },
                                onStateChange = { playing ->
                                    isLoading = false
                                    latestOnPlaybackChanged(playing)
                                },
                                onError = { code ->
                                    isLoading = false
                                    errorCode = code
                                }
                            ),
                            "MoonightBridge"
                        )

                        loadedVideoId = safeVideoId
                        loadDataWithBaseURL(
                            EMBED_BASE_URL,
                            buildYouTubeIframeHtml(safeVideoId),
                            "text/html",
                            "UTF-8",
                            EMBED_BASE_URL
                        )
                        webViewRef = this
                    }
                }
            )

            if (isLoading && errorCode == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NightDeepTop.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = MoonPurpleAccent,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.sound_yt_player_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CreamTextMuted
                        )
                    }
                }
            }

            val currentError = errorCode
            if (currentError != null) {
                val message = if (currentError in setOf(101, 150, 153)) {
                    stringResource(R.string.sound_yt_embed_restricted, currentError)
                } else {
                    stringResource(R.string.sound_yt_player_failed)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NightDeepTop.copy(alpha = 0.94f))
                        .padding(16.dp)
                        .testTag("youtube_embed_error"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = SleepAmber,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CreamText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    openExternalYouTube(
                                        context,
                                        Uri.parse("https://www.youtube.com/watch?v=$safeVideoId")
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MoonPurpleAccent,
                                    contentColor = CreamText
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("youtube_open_external_error_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.sound_yt_open_external))
                            }
                            OutlinedButton(
                                onClick = { reloadNonce += 1 },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("youtube_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = CreamText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.sound_yt_retry),
                                    color = CreamText
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = {
                    openExternalYouTube(
                        context,
                        Uri.parse("https://www.youtube.com/watch?v=$safeVideoId")
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("youtube_open_external_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = MoonPurpleSoft,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.sound_yt_open_external),
                    color = MoonPurpleSoft,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

private fun openExternalYouTube(context: Context, uri: Uri) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

private fun buildYouTubeIframeHtml(initialVideoId: String): String {
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <meta name="referrer" content="strict-origin-when-cross-origin">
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
                    border: 0;
                }
            </style>
        </head>
        <body>
            <div id="player"></div>
            <script>
                var ytPlayer = null;
                var pendingVideoId = '$initialVideoId';
                var fallbackUsed = false;

                function applyIframeAttributes() {
                    var el = document.querySelector('#player');
                    if (el && el.tagName === 'IFRAME') {
                        el.setAttribute('referrerpolicy', 'strict-origin-when-cross-origin');
                        el.setAttribute('allow', 'autoplay; encrypted-media; picture-in-picture; fullscreen');
                        el.setAttribute('allowfullscreen', 'true');
                    }
                }

                window.moonightFallbackIframe = function() {
                    if (fallbackUsed || ytPlayer) return;
                    fallbackUsed = true;
                    var container = document.getElementById('player');
                    if (container) {
                        var iframe = document.createElement('iframe');
                        iframe.id = 'player';
                        iframe.style.width = '100%';
                        iframe.style.height = '100%';
                        iframe.style.border = '0';
                        iframe.setAttribute('referrerpolicy', 'strict-origin-when-cross-origin');
                        iframe.setAttribute('allow', 'autoplay; encrypted-media; picture-in-picture; fullscreen');
                        iframe.setAttribute('allowfullscreen', 'true');
                        iframe.src = 'https://www.youtube.com/embed/' + encodeURIComponent(pendingVideoId) + '?playsinline=1&autoplay=1&rel=0&modestbranding=1';
                        iframe.onload = function() {
                            if (window.MoonightBridge) {
                                window.MoonightBridge.onPlayerReady();
                            }
                        };
                        container.parentNode.replaceChild(iframe, container);
                    }
                };

                function onYouTubeIframeAPIReady() {
                    if (fallbackUsed) return;
                    ytPlayer = new YT.Player('player', {
                        width: '100%',
                        height: '100%',
                        videoId: pendingVideoId,
                        playerVars: {
                            'autoplay': 1,
                            'playsinline': 1,
                            'rel': 0,
                            'modestbranding': 1,
                            'enablejsapi': 1,
                            'origin': '$EMBED_ORIGIN'
                        },
                        events: {
                            'onReady': function(event) {
                                applyIframeAttributes();
                                if (window.MoonightBridge) {
                                    window.MoonightBridge.onPlayerReady();
                                }
                                event.target.playVideo();
                            },
                            'onStateChange': function(event) {
                                if (window.MoonightBridge) {
                                    window.MoonightBridge.onPlayerState(event.data);
                                }
                            },
                            'onError': function(event) {
                                if (window.MoonightBridge) {
                                    window.MoonightBridge.onPlayerError(event.data);
                                }
                            }
                        }
                    });
                    applyIframeAttributes();
                }

                window.moonightLoadVideo = function(vid) {
                    pendingVideoId = vid;
                    if (ytPlayer && typeof ytPlayer.loadVideoById === 'function') {
                        ytPlayer.loadVideoById(vid);
                    } else {
                        var el = document.querySelector('iframe#player');
                        if (el) {
                            el.src = 'https://www.youtube.com/embed/' + encodeURIComponent(vid) + '?playsinline=1&autoplay=1&rel=0&modestbranding=1';
                        }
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

                setTimeout(function() {
                    if (!ytPlayer && typeof window.YT === 'undefined') {
                        window.moonightFallbackIframe();
                    }
                }, 4500);
            </script>
            <script src="https://www.youtube.com/iframe_api" onerror="window.moonightFallbackIframe()"></script>
        </body>
        </html>
    """.trimIndent()
}
