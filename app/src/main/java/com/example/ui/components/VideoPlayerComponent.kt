package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendErrorReason
import com.example.data.remote.PlayableVideoSource
import kotlinx.coroutines.delay

/**
 * Security and format guard ensuring ExoPlayer only ever plays approved local/bundled
 * URIs or direct HTTPS/loopback streams, never YouTube watch/embed URLs.
 */
object VideoPlaybackGuard {
    fun isAllowedPlayableUri(uriString: String?): Boolean {
        val clean = uriString?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        if (AuthenticatedMediaLoader.isYouTubeUrl(clean)) return false
        val scheme = runCatching { Uri.parse(clean).scheme?.lowercase() }.getOrNull()
        return scheme == "android.resource" ||
            scheme == "file" ||
            scheme == "content" ||
            scheme == "asset" ||
            scheme == "https" ||
            scheme == "http"
    }

    fun hasPlayableVideoSource(storagePath: String?, externalUrl: String?): Boolean {
        val hasStorage = !storagePath.isNullOrBlank() &&
            !AuthenticatedMediaLoader.isYouTubeUrl(storagePath)
        val hasExternal = !externalUrl.isNullOrBlank() &&
            !AuthenticatedMediaLoader.isYouTubeUrl(externalUrl)
        return hasStorage || hasExternal
    }
}

private val PLAYBACK_SPEEDS = listOf(1.0f, 1.25f, 1.5f, 0.75f)

/**
 * ExoPlayer-backed lesson video player for both Guest and Authenticated student sessions.
 * Supports local bundled `android.resource://` MP4s, cached files, presigned R2 URLs, and
 * authenticated Firebase Storage streams with custom HTTP headers while strictly blocking
 * YouTube URLs.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerComponent(
    lessonId: String,
    durationLabel: String,
    fallbackDurationMinutes: Int,
    videoStoragePath: String?,
    videoExternalUrl: String?,
    modifier: Modifier = Modifier,
    sourceResolver: suspend (storagePath: String?, externalUrl: String?, forceRefresh: Boolean, context: Context) -> Result<PlayableVideoSource> = { path, external, refresh, ctx ->
        AuthenticatedMediaLoader.resolvePlayableVideoSource(
            storagePath = path,
            externalUrl = external,
            forceRefresh = refresh,
            context = ctx
        )
    },
    isOnlineProvider: (Context) -> Boolean = { ctx ->
        AuthenticatedMediaLoader.hasActiveInternetConnection(ctx)
    }
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val circleHighlight = colors.onPrimary.copy(alpha = 0.14f)

    val hasVideoSlot = remember(lessonId, videoStoragePath, videoExternalUrl) {
        VideoPlaybackGuard.hasPlayableVideoSource(videoStoragePath, videoExternalUrl)
    }
    val canPlayOffline = remember(lessonId, videoStoragePath, videoExternalUrl) {
        AuthenticatedMediaLoader.canResolveVideoOffline(
            context = context,
            storagePath = videoStoragePath,
            externalUrl = videoExternalUrl
        )
    }

    var isVideoActive by remember(lessonId) {
        mutableStateOf(
            hasVideoSlot && (canPlayOffline || isOnlineProvider(context))
        )
    }
    var videoLoadNonce by remember(lessonId) { mutableIntStateOf(0) }
    var firebaseFallbackNonce by remember(lessonId) { mutableIntStateOf(0) }
    var resolvedVideo by remember(lessonId) { mutableStateOf<PlayableVideoSource?>(null) }
    var isResolvingVideo by remember(lessonId) { mutableStateOf(false) }
    var isBufferingVideo by remember(lessonId) { mutableStateOf(false) }
    var isOfflineVideoError by remember(lessonId) { mutableStateOf(false) }
    var videoError by remember(lessonId) { mutableStateOf<String?>(null) }

    var attachedPlayer by remember(lessonId) { mutableStateOf<ExoPlayer?>(null) }
    var isPrepared by remember(lessonId) { mutableStateOf(false) }
    var isPlaying by remember(lessonId) { mutableStateOf(false) }
    var positionMillis by remember(lessonId) { mutableLongStateOf(0L) }
    var durationMillis by remember(lessonId) { mutableLongStateOf(0L) }
    var isScrubbing by remember(lessonId) { mutableStateOf(false) }
    var scrubMillis by remember(lessonId) { mutableLongStateOf(0L) }
    var speedIndex by remember(lessonId) { mutableIntStateOf(0) }
    val playbackSpeed = PLAYBACK_SPEEDS[speedIndex]

    fun startOrRetryVideo() {
        if (!hasVideoSlot) return
        if (!canPlayOffline && !isOnlineProvider(context)) {
            isVideoActive = true
            isResolvingVideo = false
            isBufferingVideo = false
            isPlaying = false
            isOfflineVideoError = true
            videoError = "You are offline. Connect to the internet to stream this video."
            return
        }
        isOfflineVideoError = false
        videoError = null
        isPrepared = false
        isPlaying = false
        firebaseFallbackNonce = 0
        if (isVideoActive) {
            videoLoadNonce++
        } else {
            isVideoActive = true
        }
    }

    fun togglePlayPause() {
        val player = attachedPlayer
        if (!isVideoActive || videoError != null || resolvedVideo == null || player == null) {
            startOrRetryVideo()
            return
        }
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED ||
                (durationMillis > 0L && player.currentPosition >= durationMillis - 250L)
            ) {
                player.seekTo(0L)
                positionMillis = 0L
            }
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.play()
        }
    }

    fun seekBy(deltaMillis: Long) {
        val player = attachedPlayer ?: return
        if (!isPrepared) return
        val maxDuration = if (durationMillis > 0L) durationMillis else Long.MAX_VALUE
        val target = (player.currentPosition + deltaMillis).coerceIn(0L, maxDuration)
        player.seekTo(target)
        positionMillis = target
    }

    fun cycleSpeed() {
        speedIndex = (speedIndex + 1) % PLAYBACK_SPEEDS.size
        attachedPlayer?.setPlaybackSpeed(PLAYBACK_SPEEDS[speedIndex])
    }

    // Resolve signed R2 / Firebase Storage / local bundled MP4 source without leaking YouTube URLs.
    LaunchedEffect(lessonId, isVideoActive, videoLoadNonce) {
        if (!isVideoActive || !hasVideoSlot) return@LaunchedEffect
        if (!canPlayOffline && !isOnlineProvider(context)) {
            resolvedVideo = null
            isResolvingVideo = false
            isBufferingVideo = false
            isOfflineVideoError = true
            videoError = "You are offline. Connect to the internet to stream this video."
            return@LaunchedEffect
        }
        isResolvingVideo = true
        isOfflineVideoError = false
        videoError = null
        isPrepared = false
        isPlaying = false
        val res = sourceResolver(
            videoStoragePath,
            videoExternalUrl,
            videoLoadNonce > 0,
            context
        )
        res.onSuccess { source ->
            val rawUri = source.uri.toString()
            if (!VideoPlaybackGuard.isAllowedPlayableUri(rawUri)) {
                resolvedVideo = null
                isResolvingVideo = false
                isBufferingVideo = false
                videoError = "Only secure direct or bundled video files are supported."
            } else {
                resolvedVideo = source
                isResolvingVideo = false
                isBufferingVideo = true
            }
        }.onFailure { err ->
            resolvedVideo = null
            isResolvingVideo = false
            isBufferingVideo = false
            val reason = (err as? BackendCallException)?.reason
            isOfflineVideoError = reason == BackendErrorReason.UNAVAILABLE
            videoError = err.message ?: "Unable to load lesson video."
        }
    }

    // Automatic fallback to authenticated Firebase Storage when a signed R2 URL fails during playback.
    LaunchedEffect(lessonId, firebaseFallbackNonce) {
        val path = videoStoragePath?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (firebaseFallbackNonce <= 0) return@LaunchedEffect
        isResolvingVideo = true
        isBufferingVideo = false
        isOfflineVideoError = false
        videoError = null
        val fallback = AuthenticatedMediaLoader.resolveFirebaseStorageVideoSource(path)
        fallback.onSuccess { source ->
            if (VideoPlaybackGuard.isAllowedPlayableUri(source.uri.toString())) {
                resolvedVideo = source
                isResolvingVideo = false
                isBufferingVideo = true
            } else {
                resolvedVideo = null
                isResolvingVideo = false
                videoError = "Unsupported fallback media URL."
            }
        }.onFailure { err ->
            resolvedVideo = null
            isResolvingVideo = false
            isBufferingVideo = false
            val reason = (err as? BackendCallException)?.reason
            isOfflineVideoError = reason == BackendErrorReason.UNAVAILABLE
            videoError = err.message ?: "Unable to stream lesson video."
        }
    }

    // Keep ExoPlayer playback state strictly tied to the screen lifecycle.
    DisposableEffect(lifecycleOwner, attachedPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                attachedPlayer?.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Create and release ExoPlayer cleanly whenever the resolved PlayableVideoSource changes.
    val activeSource = resolvedVideo
    val exoPlayer = remember(lessonId, activeSource?.uri, activeSource?.headers) {
        if (activeSource == null || !VideoPlaybackGuard.isAllowedPlayableUri(activeSource.uri.toString())) {
            null
        } else {
            runCatching {
                buildConfiguredExoPlayer(context, activeSource)
            }.onFailure { err ->
                isResolvingVideo = false
                isBufferingVideo = false
                videoError = err.message ?: "Unable to initialize video player."
            }.getOrNull()
        }
    }

    DisposableEffect(exoPlayer) {
        attachedPlayer = exoPlayer
        if (exoPlayer == null) {
            onDispose {
                attachedPlayer = null
                isPrepared = false
                isPlaying = false
            }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> {
                            isBufferingVideo = true
                        }
                        Player.STATE_READY -> {
                            isBufferingVideo = false
                            isPrepared = true
                            val realDuration = exoPlayer.duration
                            if (realDuration != C.TIME_UNSET && realDuration > 0L) {
                                durationMillis = realDuration
                            }
                        }
                        Player.STATE_ENDED -> {
                            isBufferingVideo = false
                            isPlaying = false
                            if (durationMillis > 0L) {
                                positionMillis = durationMillis
                            }
                        }
                        Player.STATE_IDLE -> Unit
                    }
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBufferingVideo = false
                    isPrepared = false
                    isPlaying = false
                    val source = activeSource
                    val canTryFirebase = source != null &&
                        !source.isExternalUrl &&
                        !videoStoragePath.isNullOrBlank() &&
                        firebaseFallbackNonce == 0 &&
                        source.uri.scheme?.startsWith("http", ignoreCase = true) == true &&
                        source.uri.host?.contains("firebasestorage", ignoreCase = true) != true

                    if (canTryFirebase) {
                        firebaseFallbackNonce++
                    } else {
                        val online = isOnlineProvider(context)
                        isOfflineVideoError = !online && !canPlayOffline
                        videoError = if (isOfflineVideoError) {
                            "You are offline. Connect to the internet and tap Retry."
                        } else {
                            "Unable to play video (${error.errorCodeName})."
                        }
                    }
                }
            }
            exoPlayer.addListener(listener)
            exoPlayer.setPlaybackSpeed(playbackSpeed)
            exoPlayer.playWhenReady = true
            exoPlayer.prepare()

            onDispose {
                exoPlayer.removeListener(listener)
                exoPlayer.release()
                if (attachedPlayer === exoPlayer) {
                    attachedPlayer = null
                }
                isPrepared = false
                isPlaying = false
            }
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isScrubbing) {
        while (exoPlayer != null) {
            if (!isScrubbing) {
                val dur = exoPlayer.duration
                if (dur != C.TIME_UNSET && dur > 0L) {
                    durationMillis = dur
                }
                positionMillis = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            delay(250L)
        }
    }

    val totalDisplayMillis = if (durationMillis > 0L) {
        durationMillis
    } else {
        (fallbackDurationMinutes.coerceAtLeast(0) * 60_000L)
    }
    val sliderDisplayMillis = if (isScrubbing) scrubMillis else positionMillis

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("lesson_video_slot")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        if (isVideoActive && exoPlayer != null && videoError == null) {
                            Color.Black
                        } else {
                            colors.surface
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !hasVideoSlot -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawCircle(
                                    color = circleHighlight,
                                    radius = size.height * 0.6f,
                                    center = Offset(size.width * 0.12f, size.height * 0.2f)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.primaryContainer,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.VideoLibrary,
                                            contentDescription = "Video not yet attached",
                                            tint = colors.primary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                StatusPill(
                                    text = "Video Pending Upload • $durationLabel",
                                    containerColor = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer
                                )
                            }
                        }
                    }

                    !isVideoActive -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { startOrRetryVideo() }
                                .testTag("video_initial_play_button")
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawCircle(
                                    color = circleHighlight,
                                    radius = size.height * 0.6f,
                                    center = Offset(size.width * 0.12f, size.height * 0.2f)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.primary,
                                    modifier = Modifier.size(60.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play lesson video",
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                StatusPill(
                                    text = "Tap Play to Watch • $durationLabel",
                                    containerColor = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer
                                )
                            }
                        }
                    }

                    videoError != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .testTag(
                                    if (isOfflineVideoError) "video_offline_state" else "video_error_state"
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isOfflineVideoError) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = videoError ?: "Playback failed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { startOrRetryVideo() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("video_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(enabled = isPrepared) { togglePlayPause() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (exoPlayer != null) {
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            useController = false
                                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                                            keepScreenOn = true
                                            player = exoPlayer
                                        }
                                    },
                                    update = { playerView ->
                                        if (playerView.player !== exoPlayer) {
                                            playerView.player = exoPlayer
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("exoplayer_surface_view")
                                )
                            }

                            if (isResolvingVideo || isBufferingVideo) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surface.copy(alpha = 0.92f),
                                    modifier = Modifier.testTag("video_loading_indicator")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.primary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Loading video...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.onSurface
                                        )
                                    }
                                }
                            } else if (isPrepared && !isPlaying) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.primary.copy(alpha = 0.92f),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clickable { togglePlayPause() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Resume video",
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Persistent ExoPlayer Control Deck
            Surface(
                color = colors.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_controls_bar")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val maxRange = totalDisplayMillis.coerceAtLeast(1L).toFloat()
                        Slider(
                            value = sliderDisplayMillis.coerceIn(0L, maxRange.toLong()).toFloat(),
                            onValueChange = { value ->
                                isScrubbing = true
                                scrubMillis = value.toLong()
                            },
                            onValueChangeFinished = {
                                val target = scrubMillis.coerceIn(0L, maxRange.toLong())
                                attachedPlayer?.let { player ->
                                    if (isPrepared) {
                                        player.seekTo(target)
                                        positionMillis = target
                                    }
                                }
                                isScrubbing = false
                            },
                            valueRange = 0f..maxRange,
                            enabled = hasVideoSlot && isPrepared && videoError == null,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.primary,
                                activeTrackColor = colors.primary,
                                inactiveTrackColor = colors.outline.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_seek_slider")
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = "${formatVideoDurationMs(sliderDisplayMillis)} / ${formatVideoDurationMs(totalDisplayMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .testTag("video_time_readout")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { togglePlayPause() },
                            enabled = hasVideoSlot && !isResolvingVideo,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause video" else "Play video",
                                tint = if (hasVideoSlot) colors.primary else colors.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { seekBy(-10_000L) },
                            enabled = hasVideoSlot && isPrepared && videoError == null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_rewind_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = if (hasVideoSlot && isPrepared) colors.onSurface else colors.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { seekBy(10_000L) },
                            enabled = hasVideoSlot && isPrepared && videoError == null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = if (hasVideoSlot && isPrepared) colors.onSurface else colors.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        TextButton(
                            onClick = { cycleSpeed() },
                            enabled = hasVideoSlot && attachedPlayer != null,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("video_speed_button")
                        ) {
                            Text(
                                text = formatSpeedLabel(playbackSpeed),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun buildConfiguredExoPlayer(
    context: Context,
    source: PlayableVideoSource
): ExoPlayer {
    require(VideoPlaybackGuard.isAllowedPlayableUri(source.uri.toString())) {
        "Blocked disallowed video URI scheme or host."
    }

    val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .apply {
            if (source.headers.isNotEmpty()) {
                setDefaultRequestProperties(source.headers)
            }
        }

    val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
    val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(mediaSourceFactory)
        .build()
        .apply {
            setMediaItem(MediaItem.fromUri(source.uri))
        }
}

private fun formatVideoDurationMs(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L)) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}

private fun formatSpeedLabel(speed: Float): String {
    return if (speed == 1.0f) "1x" else "${speed}x"
}
