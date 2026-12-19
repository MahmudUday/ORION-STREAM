package com.orion.stream.player

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.orion.stream.data.Video
import com.orion.stream.ui.theme.LocalOrionPalette
import com.orion.stream.ui.theme.OrionTheme

/**
 * Bridge between the official YouTube IFrame Player API (running in a WebView)
 * and the native ORION STREAM player controls.
 */
class YouTubeBridge {
    @Volatile
    var isPlaying: Boolean = false

    @Volatile
    var lastPositionMs: Long = 0L

    @Volatile
    var lastDurationMs: Long = 0L

    var readyListener: (() -> Unit)? = null
    var errorListener: ((Int) -> Unit)? = null
    var stateListener: ((Int) -> Unit)? = null
    var progressListener: ((Long, Long, Boolean) -> Unit)? = null
    var pauseRequested: (() -> Unit)? = null

    fun pausePlayer() {
        pauseRequested?.invoke()
    }

    @JavascriptInterface
    fun onPlayerReady() {
        readyListener?.invoke()
    }

    @JavascriptInterface
    fun onState(state: Int) {
        isPlaying = state == 1
        stateListener?.invoke(state)
    }

    @JavascriptInterface
    fun onProgress(positionSeconds: Double, durationSeconds: Double, state: Int) {
        lastPositionMs = (positionSeconds.coerceAtLeast(0.0) * 1000.0).toLong()
        if (durationSeconds > 0.0) lastDurationMs = (durationSeconds * 1000.0).toLong()
        isPlaying = state == 1
        progressListener?.invoke(lastPositionMs, lastDurationMs, isPlaying)
    }

    @JavascriptInterface
    fun onPlayerError(code: Int) {
        isPlaying = false
        errorListener?.invoke(code)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YouTubePlayerScreen(
    video: Video,
    youtubeId: String,
    bridge: YouTubeBridge,
    startPositionMs: Long,
    autoRotate: Boolean,
    onBack: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val palette = LocalOrionPalette.current
    val context = LocalContext.current
    val activity = context as? Activity
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val startSeconds = (startPositionMs / 1000L).toInt().coerceAtLeast(0)
    val html = remember(youtubeId, startSeconds) { buildYouTubeHtml(youtubeId, startSeconds) }

    var ready by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var errorCode by remember { mutableStateOf<Int?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    val loadPlayer: (WebView) -> Unit = { web ->
        web.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null)
    }

    DisposableEffect(bridge, mainHandler) {
        bridge.readyListener = {
            mainHandler.post {
                ready = true
                errorCode = null
            }
        }
        bridge.errorListener = { code ->
            mainHandler.post {
                errorCode = code
                playing = false
                ready = false
            }
        }
        bridge.stateListener = { state ->
            mainHandler.post {
                playing = state == 1
                if (state == 0) ready = true
            }
        }
        bridge.progressListener = { position, _ , isPlaying ->
            mainHandler.post {
                playing = isPlaying
                if (position > 0L) ready = true
            }
        }
        bridge.pauseRequested = {
            webViewRef.value?.evaluateJavascript(
                "if (window.orionPlayer && window.orionPlayer.pauseVideo) { window.orionPlayer.pauseVideo(); }",
                null
            )
        }
        onDispose {
            bridge.readyListener = null
            bridge.errorListener = null
            bridge.stateListener = null
            bridge.progressListener = null
            bridge.pauseRequested = null
        }
    }

    fun runJs(script: String) {
        webViewRef.value?.evaluateJavascript(script, null)
    }

    BackHandler(enabled = fullscreen) {
        fullscreen = false
        applyFullscreen(activity, false, autoRotate)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(AndroidColor.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val uri = request?.url ?: return false
                            val host = uri.host.orEmpty().lowercase()
                            val allowed = host.endsWith("youtube.com") ||
                                host.endsWith("youtu.be") ||
                                host.endsWith("ytimg.com") ||
                                host.endsWith("ggpht.com") ||
                                host.endsWith("googlevideo.com") ||
                                host.endsWith("gstatic.com") ||
                                host.endsWith("google.com") ||
                                host.endsWith("googleapis.com") ||
                                uri.scheme == "about" ||
                                uri.scheme == "data"
                            return !allowed
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                mainHandler.post {
                                    errorCode = -1
                                    ready = false
                                    playing = false
                                }
                            }
                        }
                    }
                    addJavascriptInterface(bridge, "OrionAndroid")
                    webViewRef.value = this
                    loadPlayer(this)
                }
            },
            update = { view ->
                if (view.url == null && webViewRef.value == null) {
                    webViewRef.value = view
                }
            }
        )

        val failure = errorCode
        if (failure == null) {
            if (!ready) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp),
                    color = palette.primary,
                    strokeWidth = 3.dp
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "YouTube  •  Embedded player",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = {
                        val next = !fullscreen
                        fullscreen = next
                        applyFullscreen(activity, next, autoRotate)
                    }) {
                        Icon(
                            imageVector = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = if (fullscreen) "Exit fullscreen" else "Fullscreen landscape",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onOpenExternal) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Open in YouTube", tint = Color.White)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    PlayerIconButton(Icons.Rounded.Replay10, "Back 10 seconds", {
                        runJs("if (window.orionPlayer) { var t = window.orionPlayer.getCurrentTime() || 0; window.orionPlayer.seekTo(Math.max(0, t - 10), true); }")
                    })
                    Spacer(Modifier.width(14.dp))
                    PlayerCenterButton(playing = playing, onClick = {
                        if (playing) {
                            runJs("if (window.orionPlayer) { window.orionPlayer.pauseVideo(); }")
                        } else {
                            runJs("if (window.orionPlayer) { window.orionPlayer.playVideo(); }")
                        }
                    })
                    Spacer(Modifier.width(14.dp))
                    PlayerIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", {
                        runJs("if (window.orionPlayer) { var t = window.orionPlayer.getCurrentTime() || 0; window.orionPlayer.seekTo(t + 10, true); }")
                    })
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Official YouTube IFrame Player API  •  Controls: play, pause, ±10s",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black)
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFFF7A8A),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Embedded YouTube player unavailable",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = youtubeErrorMessage(failure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onOpenExternal,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onAccent)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open in YouTube", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(9.dp))
                OutlinedButton(
                    onClick = {
                        errorCode = null
                        ready = false
                        playing = false
                        webViewRef.value?.let { loadPlayer(it) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Text("Try embedded player again", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onBack) {
                    Text("Back to library", color = Color.White.copy(alpha = 0.75f))
                }
            }
        }
    }
}

private fun youtubeErrorMessage(code: Int): String = when (code) {
    2 -> "The YouTube link is not valid."
    5 -> "This video cannot play in the embedded HTML5 player."
    100 -> "This video is unavailable, private, or has been removed."
    101, 150, 153 -> "The owner of this video does not allow embedded playback. Open it in YouTube instead."
    -1, -2 -> "The embedded player could not load. Check your internet connection or open it in YouTube."
    else -> "YouTube returned error $code. Open this video in the YouTube app or browser instead."
}

private fun buildYouTubeHtml(videoId: String, startSeconds: Int): String = """
<!DOCTYPE html>
<html>
<head>
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
  <style>
    html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
    #player { width: 100%; height: 100%; }
    iframe { width: 100%; height: 100%; border: 0; display: block; }
  </style>
</head>
<body>
  <div id="player"></div>
  <script>
    function onYouTubeIframeAPIReady() {
      window.orionPlayer = new YT.Player('player', {
        width: '100%',
        height: '100%',
        videoId: '$videoId',
        playerVars: {
          autoplay: 1,
          controls: 0,
          rel: 0,
          playsinline: 1,
          modestbranding: 1,
          enablejsapi: 1,
          start: $startSeconds,
          origin: 'https://www.youtube.com'
        },
        events: {
          'onReady': function (event) {
            OrionAndroid.onPlayerReady();
            event.target.playVideo();
          },
          'onStateChange': function (event) {
            OrionAndroid.onState(event.data);
          },
          'onError': function (event) {
            OrionAndroid.onPlayerError(event.data);
          }
        }
      });
      setInterval(function () {
        try {
          if (window.orionPlayer && window.orionPlayer.getCurrentTime) {
            OrionAndroid.onProgress(
              window.orionPlayer.getCurrentTime() || 0,
              window.orionPlayer.getDuration() || 0,
              window.orionPlayer.getPlayerState()
            );
          }
        } catch (error) {}
      }, 1000);
    }
  </script>
  <script src="https://www.youtube.com/iframe_api" onerror="OrionAndroid.onPlayerError(-1)"></script>
</body>
</html>
""".trimIndent()
