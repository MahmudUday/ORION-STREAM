package com.orion.stream.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.util.Rational
import android.util.TypedValue
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.orion.stream.OrionApp
import com.orion.stream.data.AppSettings
import com.orion.stream.data.OrionRepository
import com.orion.stream.data.PLAYBACK_SPEEDS
import com.orion.stream.data.SUBTITLE_LANGUAGES
import com.orion.stream.data.Video
import com.orion.stream.data.formatPlaybackSpeed
import com.orion.stream.data.formatTime
import com.orion.stream.data.parseYouTubeId
import com.orion.stream.data.sourceHost
import com.orion.stream.data.sourceKind
import com.orion.stream.ui.theme.LocalOrionPalette
import com.orion.stream.ui.theme.OrionTheme
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

class PlayerActivity : ComponentActivity() {

    private var exoPlayer: ExoPlayer? = null
    private var currentVideo: Video? = null
    private var repository: OrionRepository? = null
    private var youTubeBridge: YouTubeBridge? = null
    private var pipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as OrionApp).repository
        repository = repo
        val videoId = intent.getStringExtra(EXTRA_VIDEO_ID)
        val video = repo.videos.value.firstOrNull { it.id == videoId }
        if (video == null) {
            Toast.makeText(this, "This video is no longer in your library.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        currentVideo = video
        repo.markPlayed(video.id)

        val initialSettings = repo.settings.value
        if (!initialSettings.autoRotate) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        enableEdgeToEdge()
        val youtubeId = parseYouTubeId(video.url)
        if (youtubeId == null) {
            exoPlayer = buildExoPlayer(video, initialSettings)
        }

        setContent {
            val settings by repo.settings.collectAsState()
            OrionTheme(settings = settings, forceDark = true) {
                val palette = LocalOrionPalette.current
                val context = LocalContext.current
                val window = (context as? Activity)?.window

                LaunchedEffect(settings.keepAwake, window) {
                    if (window != null) {
                        if (settings.keepAwake) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                }
                DisposableEffect(window) {
                    onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                }

                if (youtubeId != null) {
                    val bridge = remember(video.id) { YouTubeBridge() }
                    DisposableEffect(bridge) {
                        youTubeBridge = bridge
                        onDispose { if (youTubeBridge === bridge) youTubeBridge = null }
                    }
                    YouTubePlayerScreen(
                        video = video,
                        youtubeId = youtubeId,
                        bridge = bridge,
                        startPositionMs = video.resumePositionMs(settings.autoResume),
                        autoRotate = settings.autoRotate,
                        onBack = { finish() },
                        onOpenExternal = { openExternally(this@PlayerActivity, canonicalYouTubeUrl(youtubeId)) }
                    )
                } else {
                    val player = exoPlayer
                    if (player != null) {
                        ExoPlayerScreen(
                            player = player,
                            video = video,
                            settings = settings,
                            pipMode = pipMode,
                            onBack = { finish() },
                            onEnterPip = { enterPip() },
                            onOpenExternal = { openExternally(this@PlayerActivity, video.url) }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.background),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Unable to start the player.", color = palette.textPrimary)
                        }
                    }
                }
            }
        }
    }

    private fun buildExoPlayer(video: Video, settings: AppSettings): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        return ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(audioAttributes, true)
            setHandleAudioBecomingNoisy(true)
            setMediaSource(
                DefaultMediaSourceFactory(this@PlayerActivity)
                    .createMediaSource(MediaItem.fromUri(video.url))
            )
            val selection = trackSelectionParameters.buildUpon()
                .setPreferredTextLanguage(settings.subtitleLanguage.ifBlank { null })
                .setSelectUndeterminedTextLanguage(true)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.subtitlesEnabled)
                .build()
            trackSelectionParameters = selection
            val resumeAt = video.resumePositionMs(settings.autoResume)
            if (resumeAt > 0L) seekTo(resumeAt)
            setPlaybackSpeed(settings.defaultSpeed)
            prepare()
            playWhenReady = true
        }
    }

    private fun saveProgress() {
        val video = currentVideo ?: return
        val repo = repository ?: return
        val player = exoPlayer
        if (player != null) {
            val position = player.currentPosition.coerceAtLeast(0L)
            val rawDuration = player.duration
            val duration = if (rawDuration == C.TIME_UNSET || rawDuration < 0L) 0L else rawDuration
            if (position > 0L) repo.saveProgress(video.id, position, duration)
        } else {
            youTubeBridge?.let { bridge ->
                if (bridge.lastPositionMs > 0L) {
                    repo.saveProgress(video.id, bridge.lastPositionMs, bridge.lastDurationMs)
                }
            }
        }
    }

    private fun enterPip() {
        if (pipMode) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val player = exoPlayer ?: return
        val size = player.videoSize
        val ratio = if (size.width > 0 && size.height > 0) {
            Rational(size.width, size.height)
        } else {
            Rational(16, 9)
        }
        runCatching {
            enterPictureInPictureMode(
                android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(ratio)
                    .build()
            )
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isFinishing && exoPlayer?.isPlaying == true &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            enterPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode = isInPictureInPictureMode
        if (!isInPictureInPictureMode) saveProgress()
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode) {
            saveProgress()
            youTubeBridge?.pausePlayer()
            exoPlayer?.pause()
        }
    }

    override fun onDestroy() {
        saveProgress()
        youTubeBridge?.pausePlayer()
        exoPlayer?.release()
        exoPlayer = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_VIDEO_ID = "extra_video_id"
    }
}

internal fun canonicalYouTubeUrl(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"

internal fun openExternally(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (error: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this link.", Toast.LENGTH_SHORT).show()
    } catch (error: Exception) {
        Toast.makeText(context, "Could not open this link.", Toast.LENGTH_SHORT).show()
    }
}

internal fun applyFullscreen(activity: Activity?, fullscreen: Boolean, autoRotate: Boolean) {
    if (activity == null) return
    activity.requestedOrientation = if (fullscreen) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    } else if (autoRotate) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    if (fullscreen) {
        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

private data class ChoiceItem(
    val key: String,
    val label: String,
    val detail: String? = null
)

@SuppressLint("UnsafeOptInUsageError")
@Composable
private fun ExoPlayerScreen(
    player: ExoPlayer,
    video: Video,
    settings: AppSettings,
    pipMode: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val palette = LocalOrionPalette.current
    val context = LocalContext.current
    val activity = context as? Activity

    val initialDuration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: video.durationMs
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var buffering by remember {
        mutableStateOf(player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var durationMs by remember { mutableStateOf(initialDuration) }
    var positionMs by remember { mutableStateOf(player.currentPosition.coerceAtLeast(0L)) }
    var currentSpeed by remember { mutableStateOf(player.playbackParameters.speed) }
    var trackGroups by remember {
        mutableStateOf(
            (0 until player.currentTrackGroups.length).map { player.currentTrackGroups.get(it) }
        )
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var fullscreen by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableStateOf(0L) }
    var sliderDragging by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableStateOf(0f) }

    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var subtitleChoice by remember { mutableStateOf(if (settings.subtitlesEnabled) "auto" else "off") }
    var qualityChoice by remember { mutableStateOf("auto") }

    var gestureMode by remember { mutableStateOf("") }
    var gestureStartValue by remember { mutableStateOf(0.5f) }
    var gestureAccumulated by remember { mutableStateOf(0f) }
    var gestureValue by remember { mutableStateOf(0.5f) }
    var gestureHud by remember { mutableStateOf<String?>(null) }

    val wakeControls: () -> Unit = {
        controlsVisible = true
        interactionTick += 1L
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                isPlaying = isPlayingNow
                if (isPlayingNow) errorMessage = null
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    buffering = false
                    errorMessage = null
                    val d = player.duration
                    if (d != C.TIME_UNSET && d > 0L) durationMs = d
                }
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                    controlsVisible = true
                    positionMs = durationMs
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                buffering = false
                isPlaying = false
                errorMessage = error.message?.takeIf { it.isNotBlank() } ?: "The stream could not be played."
                controlsVisible = false
            }

            override fun onTracksChanged(tracks: Tracks) {
                trackGroups = (0 until player.currentTrackGroups.length).map { player.currentTrackGroups.get(it) }
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                currentSpeed = playbackParameters.speed
            }
        }
        player.addListener(listener)
        isPlaying = player.isPlaying
        buffering = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE
        currentSpeed = player.playbackParameters.speed
        trackGroups = (0 until player.currentTrackGroups.length).map { player.currentTrackGroups.get(it) }
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player) {
        while (true) {
            if (!sliderDragging) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            val d = player.duration
            if (d != C.TIME_UNSET && d > 0L) durationMs = d
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, interactionTick, showSpeedDialog, showSubtitleDialog, showQualityDialog) {
        if (controlsVisible && isPlaying && !showSpeedDialog && !showSubtitleDialog && !showQualityDialog) {
            delay(3500L)
            controlsVisible = false
        }
    }

    BackHandler(enabled = fullscreen) {
        fullscreen = false
        applyFullscreen(activity, false, settings.autoRotate)
        wakeControls()
    }

    val videoGroups = trackGroups.filter { it.type == C.TRACK_TYPE_VIDEO }
    val subtitleItems = remember(trackGroups, settings.subtitleLanguage) {
        buildList {
            add(ChoiceItem("off", "Off", "Hide all subtitles"))
            val preferred = SUBTITLE_LANGUAGES.firstOrNull { it.first == settings.subtitleLanguage }?.second
            add(ChoiceItem("auto", "Auto", preferred?.let { "Prefer $it" } ?: "Use the device language"))
            var number = 0
            trackGroups.forEachIndexed { groupIndex, group ->
                if (group.type == C.TRACK_TYPE_TEXT) {
                    for (trackIndex in 0 until group.length) {
                        number += 1
                        val format = group.getFormat(trackIndex)
                        val language = format.language?.takeIf { it.isNotBlank() }?.let { code ->
                            Locale.forLanguageTag(code).displayLanguage.takeIf { it.isNotBlank() && !it.equals(code, true) } ?: code
                        }
                        val label = format.label?.takeIf { it.isNotBlank() } ?: language ?: "Subtitle $number"
                        val detail = language?.takeIf { !it.equals(label, true) }
                        add(ChoiceItem("sub:$groupIndex:$trackIndex", label, detail))
                    }
                }
            }
        }
    }
    val selectedSubtitleKey = if (subtitleItems.any { it.key == subtitleChoice }) subtitleChoice else if (subtitleChoice == "off") "off" else "auto"

    val qualityItems = remember(trackGroups) {
        buildList {
            add(ChoiceItem("auto", "Auto", "Adaptive quality"))
            var number = 0
            trackGroups.forEachIndexed { groupIndex, group ->
                if (group.type == C.TRACK_TYPE_VIDEO) {
                    for (trackIndex in 0 until group.length) {
                        number += 1
                        val format = group.getFormat(trackIndex)
                        val label = when {
                            format.height > 0 -> "${format.height}p"
                            format.label?.isNotBlank() == true -> format.label ?: "Video $number"
                            else -> "Video $number"
                        }
                        val bitrate = if (format.bitrate > 0) "${format.bitrate / 1000} kbps" else null
                        add(ChoiceItem("qual:$groupIndex:$trackIndex", label, bitrate))
                    }
                }
            }
        }
    }
    val selectedQualityKey = if (qualityItems.any { it.key == qualityChoice }) qualityChoice else "auto"

    fun selectSubtitle(key: String) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (key == "off") {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else if (key == "auto") {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setPreferredTextLanguage(settings.subtitleLanguage.ifBlank { null })
                .setSelectUndeterminedTextLanguage(true)
        } else {
            val parts = key.split(":")
            val groupIndex = parts.getOrNull(1)?.toIntOrNull()
            val trackIndex = parts.getOrNull(2)?.toIntOrNull()
            val group = groupIndex?.let { trackGroups.getOrNull(it) }
            if (group != null && trackIndex != null) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setOverrideForType(TrackSelectionOverride(group, trackIndex))
            }
        }
        player.trackSelectionParameters = builder.build()
        subtitleChoice = key
    }

    fun selectQuality(key: String) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (key == "auto") {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        } else {
            val parts = key.split(":")
            val groupIndex = parts.getOrNull(1)?.toIntOrNull()
            val trackIndex = parts.getOrNull(2)?.toIntOrNull()
            val group = groupIndex?.let { trackGroups.getOrNull(it) }?.takeIf { it.type == C.TRACK_TYPE_VIDEO }
            if (group != null && trackIndex != null) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setOverrideForType(TrackSelectionOverride(group, trackIndex))
            }
        }
        player.trackSelectionParameters = builder.build()
        qualityChoice = key
    }

    val pauseOrPlay: () -> Unit = {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
            player.play()
        }
        wakeControls()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).also { view ->
                    view.useController = false
                    view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    view.setShutterBackgroundColor(android.graphics.Color.BLACK)
                    view.player = player
                    view.keepScreenOn = settings.keepAwake
                }
            },
            update = { view ->
                view.player = player
                view.keepScreenOn = settings.keepAwake
                view.subtitleView?.setStyle(
                    CaptionStyleCompat(
                        android.graphics.Color.WHITE,
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                        CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                        android.graphics.Color.BLACK,
                        null
                    )
                )
                view.subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, settings.subtitleTextSize)
            }
        )

        if (!pipMode && errorMessage == null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            controlsVisible = !controlsVisible
                            interactionTick += 1L
                        })
                    }
                    .pointerInput(Unit) {
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        detectDragGestures(
                            onDragStart = { offset ->
                                val act = activity ?: return@detectDragGestures
                                gestureMode = if (offset.x < size.width / 2f) "Brightness" else "Volume"
                                gestureStartValue = if (gestureMode == "Brightness") {
                                    val current = act.window.attributes.screenBrightness
                                    if (current in 0.01f..1f) current else 0.5f
                                } else {
                                    val audio = act.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
                                }
                                gestureAccumulated = 0f
                                gestureValue = gestureStartValue
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val act = activity ?: return@detectDragGestures
                                gestureAccumulated += (-dragAmount.y / (height * 0.75f))
                                val value = (gestureStartValue + gestureAccumulated).coerceIn(0f, 1f)
                                if (gestureMode == "Brightness") {
                                    act.window.attributes = act.window.attributes.apply {
                                        screenBrightness = value.coerceAtLeast(0.01f)
                                    }
                                } else {
                                    val audio = act.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    audio.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (value * max).roundToInt().coerceIn(0, max),
                                        0
                                    )
                                }
                                gestureValue = value
                                gestureHud = "${gestureMode}  ${(value * 100).roundToInt()}%"
                                interactionTick += 1L
                            },
                            onDragEnd = { gestureHud = null },
                            onDragCancel = { gestureHud = null }
                        )
                    }
            )
        }

        if (buffering && errorMessage == null && !pipMode) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp),
                color = palette.primary,
                strokeWidth = 3.dp
            )
        }

        if (!pipMode && errorMessage == null && controlsVisible) {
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
                            text = "${sourceKind(video.url)}  •  ${sourceHost(video.url)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = {
                        wakeControls()
                        onEnterPip()
                    }) {
                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                    }
                    IconButton(onClick = onOpenExternal) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Open link externally", tint = Color.White)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val maxDuration = maxOf(durationMs, 1L).toFloat()
                val sliderPosition = if (sliderDragging) sliderValue else positionMs.toFloat()
                Slider(
                    value = sliderPosition.coerceIn(0f, maxDuration),
                    onValueChange = { value ->
                        sliderDragging = true
                        sliderValue = value
                        interactionTick += 1L
                    },
                    onValueChangeFinished = {
                        player.seekTo(sliderValue.toLong())
                        sliderDragging = false
                        wakeControls()
                    },
                    valueRange = 0f..maxDuration,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primary,
                        activeTrackColor = palette.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTime(if (sliderDragging) sliderValue.toLong() else positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatTime(durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerIconButton(Icons.Rounded.Replay10, "Back 10 seconds", {
                        player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                        wakeControls()
                    })
                    PlayerCenterButton(playing = isPlaying, onClick = pauseOrPlay)
                    PlayerIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", {
                        player.seekTo(player.currentPosition + 10_000L)
                        wakeControls()
                    })
                    PlayerIconButton(
                        icon = null,
                        text = formatPlaybackSpeed(currentSpeed),
                        description = "Playback speed",
                        onClick = {
                            wakeControls()
                            showSpeedDialog = true
                        },
                        width = 46.dp
                    )
                    PlayerIconButton(Icons.Rounded.Subtitles, "Subtitles", {
                        wakeControls()
                        showSubtitleDialog = true
                    })
                    PlayerIconButton(Icons.Rounded.Tune, "Video quality", {
                        wakeControls()
                        showQualityDialog = true
                    })
                    PlayerIconButton(
                        icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        description = if (fullscreen) "Exit fullscreen" else "Fullscreen landscape",
                        onClick = {
                            val next = !fullscreen
                            fullscreen = next
                            applyFullscreen(activity, next, settings.autoRotate)
                            wakeControls()
                        }
                    )
                }
            }
        }

        gestureHud?.let { hud ->
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.76f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (gestureMode == "Volume") Icons.Rounded.VolumeUp else Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(text = hud, color = Color.White, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(gestureValue.coerceIn(0f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(palette.primary)
                    )
                }
            }
        }

        if (errorMessage != null) {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .pointerInput(Unit) { detectTapGestures { } }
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
                    text = "Playback error",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = {
                        errorMessage = null
                        buffering = true
                        player.prepare()
                        player.play()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onAccent)
                ) {
                    Text("Try again", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(9.dp))
                OutlinedButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Open link externally", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onBack) {
                    Text("Back to library", color = Color.White.copy(alpha = 0.75f))
                }
            }
        }
    }

    if (showSpeedDialog) {
        ChoiceDialog(
            title = "Playback speed",
            items = PLAYBACK_SPEEDS.map { speed ->
                ChoiceItem(
                    key = speed.toString(),
                    label = formatPlaybackSpeed(speed),
                    detail = if (speed == 1.0f) "Normal speed" else null
                )
            },
            selectedKey = currentSpeed.toString(),
            onSelect = { item ->
                val newSpeed = item.key.toFloatOrNull() ?: 1.0f
                player.setPlaybackSpeed(newSpeed)
                currentSpeed = newSpeed
                showSpeedDialog = false
                wakeControls()
            },
            onDismiss = { showSpeedDialog = false }
        )
    }

    if (showSubtitleDialog) {
        ChoiceDialog(
            title = "Subtitles",
            items = subtitleItems,
            selectedKey = selectedSubtitleKey,
            onSelect = { item ->
                selectSubtitle(item.key)
                showSubtitleDialog = false
                wakeControls()
            },
            onDismiss = { showSubtitleDialog = false }
        )
    }

    if (showQualityDialog) {
        ChoiceDialog(
            title = "Video quality",
            items = qualityItems,
            selectedKey = selectedQualityKey,
            onSelect = { item ->
                selectQuality(item.key)
                showQualityDialog = false
                wakeControls()
            },
            onDismiss = { showQualityDialog = false },
            footer = if (qualityItems.size <= 1) "Quality choices appear when this stream provides video tracks." else null
        )
    }
}

@Composable
internal fun PlayerIconButton(
    icon: ImageVector?,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    width: Dp = 40.dp,
    iconSize: Dp = 23.dp
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(width = width, height = 42.dp)
            .semantics { contentDescription = description }
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(iconSize)
            )
        } else {
            Text(
                text = text.orEmpty(),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun PlayerCenterButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOrionPalette.current
    Box(
        modifier = modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(palette.accentBrush)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (playing) "Pause" else "Play" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(29.dp)
        )
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    items: List<ChoiceItem>,
    selectedKey: String,
    onSelect: (ChoiceItem) -> Unit,
    onDismiss: () -> Unit,
    footer: String? = null
) {
    val palette = LocalOrionPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(items, key = { it.key }) { item ->
                        val selected = item.key == selectedKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(item) }
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) palette.primary else palette.textPrimary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                                if (!item.detail.isNullOrBlank()) {
                                    Text(
                                        text = item.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = palette.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                if (!footer.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = footer,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
