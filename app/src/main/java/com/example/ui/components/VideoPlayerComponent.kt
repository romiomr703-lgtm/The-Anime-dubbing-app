package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.player.EmbeddedAudioTrackOption
import com.example.data.player.StreamingPlayerEngine
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleAlignment
import com.example.data.subtitles.SubtitleAppearanceSettings
import com.example.data.subtitles.SubtitleDisplayMode
import com.example.data.subtitles.SubtitleEngine
import com.example.data.subtitles.SubtitleFontStyle
import com.example.data.subtitles.SubtitlePosition
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusReady
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Hardware-accelerated progressive streaming video player using Android [MediaPlayer] + [TextureView].
 *
 * Part 10 upgrades (fully backward-compatible with Parts 1–9):
 * - Authenticated HTTP progressive streaming (`setDataSource(ctx, uri, authHeaders)`) & HTTP Range seeking
 * - Real buffering progress bar + loading/buffering indicators
 * - Large central Play/Pause + Skip Back 10s + Skip Forward 10s overlay controls
 * - Auto-hide overlay controls while playing with smooth fade animations
 * - Playback speed selector (0.5x, 0.75x, 1x, 1.25x, 1.5x, 2x)
 * - Volume slider, Mute/Unmute, and Landscape Fullscreen mode
 * - Real embedded container audio track discovery & live track switching
 * - Live synchronized Part 7 subtitle overlay without triggering player reloads
 * - Persistent real playback progress reporting
 */
@Composable
fun StudioVideoPlayer(
    videoUriString: String,
    videoTitle: String,
    modifier: Modifier = Modifier,
    initialPositionMs: Int = 0,
    autoPlay: Boolean = false,
    audioBadgeLabel: String? = null,
    subtitleCues: List<EditableSubtitleCue> = emptyList(),
    subtitleDisplayMode: SubtitleDisplayMode = SubtitleDisplayMode.NO_SUBTITLES,
    subtitleAppearance: SubtitleAppearanceSettings = SubtitleAppearanceSettings(),
    externalSeekMs: Long? = null,
    onExternalSeekConsumed: () -> Unit = {},
    authHeaders: Map<String, String> = emptyMap(),
    initialPlaybackSpeed: Float = 1.0f,
    onPlaybackSpeedChanged: (Float) -> Unit = {},
    selectedEmbeddedAudioTrackIndex: Int? = null,
    onEmbeddedAudioTracksDiscovered: (List<EmbeddedAudioTrackOption>) -> Unit = {},
    onPlaybackProgress: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    autoHideControls: Boolean = true,
    onRetryRequested: (() -> Unit)? = null
) {
    var isFullscreen by rememberSaveable(videoUriString) { mutableStateOf(false) }
    var sharedPositionMs by rememberSaveable(videoUriString) { mutableIntStateOf(initialPositionMs) }
    var sharedVolume by rememberSaveable(videoUriString) { mutableFloatStateOf(1.0f) }
    var sharedIsMuted by rememberSaveable(videoUriString) { mutableStateOf(false) }
    var sharedWasPlaying by rememberSaveable(videoUriString) { mutableStateOf(autoPlay) }
    var sharedSpeed by rememberSaveable(videoUriString) {
        mutableFloatStateOf(StreamingPlayerEngine.normalizeSpeed(initialPlaybackSpeed))
    }

    LaunchedEffect(initialPlaybackSpeed) {
        sharedSpeed = StreamingPlayerEngine.normalizeSpeed(initialPlaybackSpeed)
    }

    LaunchedEffect(videoUriString, initialPositionMs) {
        if (initialPositionMs > 0 && sharedPositionMs == 0) {
            sharedPositionMs = initialPositionMs
        }
    }

    val context = LocalContext.current

    if (isFullscreen) {
        // Lock to landscape while in fullscreen modal and restore user's previous orientation on exit
        DisposableEffect(Unit) {
            val activity = context.findActivity()
            val previousOrientation = activity?.requestedOrientation
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            onDispose {
                if (previousOrientation != null) {
                    activity.requestedOrientation = previousOrientation
                }
            }
        }

        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                VideoPlayerSurfaceAndControls(
                    videoUriString = videoUriString,
                    videoTitle = videoTitle,
                    isFullscreen = true,
                    initialPositionMs = sharedPositionMs,
                    initialVolume = sharedVolume,
                    initialMuted = sharedIsMuted,
                    initialSpeed = sharedSpeed,
                    autoPlay = sharedWasPlaying,
                    audioBadgeLabel = audioBadgeLabel,
                    subtitleCues = subtitleCues,
                    subtitleDisplayMode = subtitleDisplayMode,
                    subtitleAppearance = subtitleAppearance,
                    externalSeekMs = externalSeekMs,
                    onExternalSeekConsumed = onExternalSeekConsumed,
                    authHeaders = authHeaders,
                    selectedEmbeddedAudioTrackIndex = selectedEmbeddedAudioTrackIndex,
                    onEmbeddedAudioTracksDiscovered = onEmbeddedAudioTracksDiscovered,
                    onPlaybackProgress = onPlaybackProgress,
                    autoHideControls = autoHideControls,
                    onRetryRequested = onRetryRequested,
                    onSpeedUpdated = { newSpeed ->
                        sharedSpeed = newSpeed
                        onPlaybackSpeedChanged(newSpeed)
                    },
                    onStateSnapshot = { pos, vol, muted, playing, spd ->
                        sharedPositionMs = pos
                        sharedVolume = vol
                        sharedIsMuted = muted
                        sharedWasPlaying = playing
                        sharedSpeed = spd
                    },
                    onToggleFullscreen = { isFullscreen = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else {
        VideoPlayerSurfaceAndControls(
            videoUriString = videoUriString,
            videoTitle = videoTitle,
            isFullscreen = false,
            initialPositionMs = sharedPositionMs,
            initialVolume = sharedVolume,
            initialMuted = sharedIsMuted,
            initialSpeed = sharedSpeed,
            autoPlay = sharedWasPlaying,
            audioBadgeLabel = audioBadgeLabel,
            subtitleCues = subtitleCues,
            subtitleDisplayMode = subtitleDisplayMode,
            subtitleAppearance = subtitleAppearance,
            externalSeekMs = externalSeekMs,
            onExternalSeekConsumed = onExternalSeekConsumed,
            authHeaders = authHeaders,
            selectedEmbeddedAudioTrackIndex = selectedEmbeddedAudioTrackIndex,
            onEmbeddedAudioTracksDiscovered = onEmbeddedAudioTracksDiscovered,
            onPlaybackProgress = onPlaybackProgress,
            autoHideControls = autoHideControls,
            onRetryRequested = onRetryRequested,
            onSpeedUpdated = { newSpeed ->
                sharedSpeed = newSpeed
                onPlaybackSpeedChanged(newSpeed)
            },
            onStateSnapshot = { pos, vol, muted, playing, spd ->
                sharedPositionMs = pos
                sharedVolume = vol
                sharedIsMuted = muted
                sharedWasPlaying = playing
                sharedSpeed = spd
            },
            onToggleFullscreen = { isFullscreen = true },
            modifier = modifier
        )
    }
}

@Composable
private fun VideoPlayerSurfaceAndControls(
    videoUriString: String,
    videoTitle: String,
    isFullscreen: Boolean,
    initialPositionMs: Int,
    initialVolume: Float,
    initialMuted: Boolean,
    initialSpeed: Float,
    autoPlay: Boolean,
    audioBadgeLabel: String?,
    subtitleCues: List<EditableSubtitleCue>,
    subtitleDisplayMode: SubtitleDisplayMode,
    subtitleAppearance: SubtitleAppearanceSettings,
    externalSeekMs: Long?,
    onExternalSeekConsumed: () -> Unit,
    authHeaders: Map<String, String>,
    selectedEmbeddedAudioTrackIndex: Int?,
    onEmbeddedAudioTracksDiscovered: (List<EmbeddedAudioTrackOption>) -> Unit,
    onPlaybackProgress: (positionMs: Long, durationMs: Long) -> Unit,
    autoHideControls: Boolean,
    onRetryRequested: (() -> Unit)?,
    onSpeedUpdated: (Float) -> Unit,
    onStateSnapshot: (positionMs: Int, volume: Float, isMuted: Boolean, isPlaying: Boolean, speed: Float) -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestAuthHeaders by rememberUpdatedState(authHeaders)
    val latestOnProgress by rememberUpdatedState(onPlaybackProgress)
    val latestOnTracksDiscovered by rememberUpdatedState(onEmbeddedAudioTracksDiscovered)

    var reloadNonce by remember(videoUriString, isFullscreen) { mutableIntStateOf(0) }
    var mediaPlayer by remember(videoUriString, isFullscreen, reloadNonce) { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember(videoUriString, isFullscreen, reloadNonce) { mutableStateOf<Surface?>(null) }
    var isPrepared by remember(videoUriString, isFullscreen, reloadNonce) { mutableStateOf(false) }
    var isBuffering by remember(videoUriString, isFullscreen, reloadNonce) { mutableStateOf(false) }
    var bufferedPercent by remember(videoUriString, isFullscreen, reloadNonce) { mutableIntStateOf(0) }
    var isPlaying by remember(videoUriString, isFullscreen, reloadNonce) { mutableStateOf(false) }
    var durationMs by remember(videoUriString, isFullscreen, reloadNonce) { mutableIntStateOf(0) }
    var currentPositionMs by remember(videoUriString, isFullscreen, reloadNonce) { mutableIntStateOf(initialPositionMs) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderPosition by remember { mutableFloatStateOf(0f) }
    var volume by remember(videoUriString, isFullscreen) { mutableFloatStateOf(initialVolume) }
    var isMuted by remember(videoUriString, isFullscreen) { mutableStateOf(initialMuted) }
    var playbackSpeed by remember(videoUriString, isFullscreen) { mutableFloatStateOf(initialSpeed) }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var lastReportedProgressTimeMs by remember(videoUriString) { mutableLongStateOf(0L) }
    var videoAspectRatio by remember(videoUriString, isFullscreen) { mutableFloatStateOf(16f / 9f) }
    var errorMessage by remember(videoUriString, isFullscreen, reloadNonce) {
        mutableStateOf(
            if (videoUriString.isBlank()) {
                "No playable video source URL or local URI is attached to this record yet."
            } else {
                null
            }
        )
    }

    fun applyVolume(player: MediaPlayer?, vol: Float, muted: Boolean) {
        val effective = if (muted) 0f else vol.coerceIn(0f, 1f)
        try {
            player?.setVolume(effective, effective)
        } catch (_: IllegalStateException) {
        }
    }

    fun applyPlaybackSpeed(player: MediaPlayer?, speed: Float, resumeIfPlaying: Boolean) {
        if (player == null) return
        try {
            val wasPlaying = player.isPlaying
            val params = player.playbackParams
            params.speed = speed
            player.playbackParams = params
            if (!wasPlaying && !resumeIfPlaying) {
                player.pause()
            }
        } catch (_: Exception) {
        }
    }

    fun seekToMs(targetMs: Long) {
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        val clamped = StreamingPlayerEngine.clampSeekPositionMs(
            currentMs = targetMs,
            deltaMs = 0L,
            durationMs = durationMs.toLong()
        ).toInt()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                player.seekTo(clamped.toLong(), MediaPlayer.SEEK_CLOSEST)
            } else {
                player.seekTo(clamped)
            }
            currentPositionMs = clamped
            if (durationMs > 0) {
                latestOnProgress(clamped.toLong(), durationMs.toLong())
            }
        } catch (_: IllegalStateException) {
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        interactionTick += 1
        try {
            if (player.isPlaying) {
                player.pause()
                isPlaying = false
                controlsVisible = true
                if (durationMs > 0) {
                    latestOnProgress(player.currentPosition.toLong(), durationMs.toLong())
                }
            } else {
                if (currentPositionMs >= durationMs && durationMs > 0) {
                    player.seekTo(0)
                    currentPositionMs = 0
                }
                applyPlaybackSpeed(player, playbackSpeed, resumeIfPlaying = true)
                player.start()
                isPlaying = true
            }
        } catch (_: IllegalStateException) {
        }
    }

    // Apply live embedded container audio track selection without reloading video
    LaunchedEffect(selectedEmbeddedAudioTrackIndex, isPrepared, mediaPlayer) {
        val idx = selectedEmbeddedAudioTrackIndex ?: return@LaunchedEffect
        val player = mediaPlayer ?: return@LaunchedEffect
        if (isPrepared) {
            try {
                player.selectTrack(idx)
            } catch (_: Exception) {
            }
        }
    }

    // Auto-hide viewport overlay controls while playing
    LaunchedEffect(autoHideControls, isPlaying, isSeeking, controlsVisible, interactionTick, speedMenuExpanded) {
        if (!autoHideControls || !isPlaying || isSeeking || speedMenuExpanded) {
            controlsVisible = true
            return@LaunchedEffect
        }
        if (controlsVisible) {
            delay(3_500L)
            if (isPlaying && !isSeeking && !speedMenuExpanded) {
                controlsVisible = false
            }
        }
    }

    // Lifecycle pause handling
    DisposableEffect(lifecycleOwner, mediaPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                try {
                    if (mediaPlayer?.isPlaying == true) {
                        val pos = mediaPlayer?.currentPosition ?: currentPositionMs
                        mediaPlayer?.pause()
                        isPlaying = false
                        controlsVisible = true
                        if (durationMs > 0) {
                            latestOnProgress(pos.toLong(), durationMs.toLong())
                        }
                    }
                } catch (_: IllegalStateException) {
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Poll current playback position & report real progress every 2s
    LaunchedEffect(mediaPlayer, isPrepared, isPlaying, isSeeking) {
        while (isPrepared && isPlaying) {
            try {
                val player = mediaPlayer
                if (player != null && player.isPlaying && !isSeeking) {
                    val pos = player.currentPosition.coerceAtLeast(0)
                    currentPositionMs = pos
                    val now = System.currentTimeMillis()
                    if (durationMs > 0 && now - lastReportedProgressTimeMs >= 2_000L) {
                        lastReportedProgressTimeMs = now
                        latestOnProgress(pos.toLong(), durationMs.toLong())
                    }
                }
            } catch (_: IllegalStateException) {
            }
            delay(200L)
        }
    }

    // External seek trigger (used by Part 9 segment preview)
    LaunchedEffect(externalSeekMs, isPrepared, mediaPlayer) {
        val target = externalSeekMs ?: return@LaunchedEffect
        if (isPrepared && mediaPlayer != null) {
            seekToMs(target)
            onExternalSeekConsumed()
        }
    }

    // Cleanup MediaPlayer & Surface cleanly on dispose
    DisposableEffect(videoUriString, isFullscreen, reloadNonce) {
        onDispose {
            val pos = try {
                mediaPlayer?.currentPosition ?: currentPositionMs
            } catch (_: Exception) {
                currentPositionMs
            }
            val playing = try {
                mediaPlayer?.isPlaying == true
            } catch (_: Exception) {
                false
            }
            if (durationMs > 0 && pos > 0) {
                latestOnProgress(pos.toLong(), durationMs.toLong())
            }
            onStateSnapshot(pos, volume, isMuted, playing, playbackSpeed)
            try {
                mediaPlayer?.stop()
            } catch (_: Exception) {
            }
            try {
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
            mediaPlayer = null
            activeSurface?.release()
            activeSurface = null
        }
    }

    val overlayVisible = !autoHideControls || controlsVisible || !isPlaying || isSeeking

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, NavyBorder, RoundedCornerShape(20.dp))
            .background(ObsidianBlack)
    ) {
        // Video Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFullscreen) {
                        Modifier.weight(1f)
                    } else {
                        Modifier.aspectRatio(videoAspectRatio.coerceIn(1.2f, 2.2f))
                    }
                )
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    controlsVisible = !controlsVisible
                    interactionTick += 1
                },
            contentAlignment = Alignment.Center
        ) {
            if (errorMessage != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .padding(20.dp)
                        .testTag("video_player_error_panel")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideocamOff,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (videoUriString.isNotBlank() || onRetryRequested != null) {
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                reloadNonce += 1
                                onRetryRequested?.invoke()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("video_player_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = GlowCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Playback", color = GlowCyan)
                        }
                    }
                }
            } else {
                androidx.compose.runtime.key(reloadNonce) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(
                                        surfaceTexture: SurfaceTexture,
                                        width: Int,
                                        height: Int
                                    ) {
                                        val surface = Surface(surfaceTexture)
                                        activeSurface = surface
                                        try {
                                            val player = MediaPlayer().apply {
                                                setAudioAttributes(
                                                    AudioAttributes.Builder()
                                                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                                        .build()
                                                )
                                                val parsedUri = Uri.parse(videoUriString)
                                                val scheme = parsedUri.scheme?.lowercase(Locale.US)
                                                when {
                                                    scheme == "http" || scheme == "https" -> {
                                                        if (latestAuthHeaders.isNotEmpty()) {
                                                            setDataSource(ctx, parsedUri, latestAuthHeaders)
                                                        } else {
                                                            setDataSource(videoUriString)
                                                        }
                                                    }
                                                    scheme == "file" && !parsedUri.path.isNullOrBlank() -> {
                                                        setDataSource(parsedUri.path)
                                                    }
                                                    else -> {
                                                        try {
                                                            setDataSource(ctx, parsedUri)
                                                        } catch (_: Exception) {
                                                            ctx.contentResolver.openFileDescriptor(parsedUri, "r")?.use { pfd ->
                                                                setDataSource(pfd.fileDescriptor)
                                                            } ?: throw IllegalStateException("Cannot open video URI descriptor")
                                                        }
                                                    }
                                                }
                                                setSurface(surface)
                                                setOnBufferingUpdateListener { _, percent ->
                                                    bufferedPercent = percent.coerceIn(0, 100)
                                                }
                                                setOnInfoListener { _, what, _ ->
                                                    when (what) {
                                                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                                            isBuffering = true
                                                            true
                                                        }
                                                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                                                            isBuffering = false
                                                            true
                                                        }
                                                        else -> false
                                                    }
                                                }
                                                setOnPreparedListener { mp ->
                                                    isPrepared = true
                                                    isBuffering = false
                                                    durationMs = mp.duration.coerceAtLeast(0)
                                                    if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                                                        videoAspectRatio =
                                                            mp.videoWidth.toFloat() / mp.videoHeight.toFloat()
                                                    }
                                                    applyVolume(mp, volume, isMuted)

                                                    // Discover real embedded container audio tracks
                                                    val discoveredAudio = runCatching {
                                                        mp.trackInfo.mapIndexedNotNull { idx, info ->
                                                            if (info.trackType == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) {
                                                                val lang = info.language?.takeIf {
                                                                    it.isNotBlank() && it != "und"
                                                                } ?: "und"
                                                                EmbeddedAudioTrackOption(
                                                                    trackIndex = idx,
                                                                    languageCode = lang,
                                                                    displayLabel = if (lang == "und") {
                                                                        "Audio Track #${idx + 1}"
                                                                    } else {
                                                                        "Audio (${lang.uppercase(Locale.US)})"
                                                                    }
                                                                )
                                                            } else {
                                                                null
                                                            }
                                                        }
                                                    }.getOrDefault(emptyList())
                                                    latestOnTracksDiscovered(discoveredAudio)

                                                    if (selectedEmbeddedAudioTrackIndex != null) {
                                                        runCatching { mp.selectTrack(selectedEmbeddedAudioTrackIndex) }
                                                    }

                                                    if (initialPositionMs > 0 && initialPositionMs < durationMs) {
                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                            mp.seekTo(initialPositionMs.toLong(), MediaPlayer.SEEK_CLOSEST)
                                                        } else {
                                                            mp.seekTo(initialPositionMs)
                                                        }
                                                        currentPositionMs = initialPositionMs
                                                    }

                                                    if (autoPlay) {
                                                        applyPlaybackSpeed(mp, playbackSpeed, resumeIfPlaying = true)
                                                        mp.start()
                                                        isPlaying = true
                                                    } else if (durationMs > 0) {
                                                        val previewMs = initialPositionMs
                                                            .coerceAtLeast(100)
                                                            .coerceAtMost((durationMs - 100).coerceAtLeast(0))
                                                        mp.seekTo(previewMs)
                                                    }
                                                }
                                                setOnCompletionListener {
                                                    isPlaying = false
                                                    controlsVisible = true
                                                    currentPositionMs = durationMs
                                                    if (durationMs > 0) {
                                                        latestOnProgress(durationMs.toLong(), durationMs.toLong())
                                                    }
                                                }
                                                setOnErrorListener { _, what, extra ->
                                                    errorMessage = decodeMediaPlayerError(what, extra)
                                                    isPrepared = false
                                                    isBuffering = false
                                                    isPlaying = false
                                                    controlsVisible = true
                                                    true
                                                }
                                                prepareAsync()
                                            }
                                            mediaPlayer = player
                                        } catch (e: Exception) {
                                            errorMessage =
                                                "Video playback unavailable: ${e.localizedMessage ?: "File missing or permission expired"}"
                                        }
                                    }

                                    override fun onSurfaceTextureSizeChanged(
                                        surfaceTexture: SurfaceTexture,
                                        width: Int,
                                        height: Int
                                    ) = Unit

                                    override fun onSurfaceTextureDestroyed(
                                        surfaceTexture: SurfaceTexture
                                    ): Boolean {
                                        try {
                                            mediaPlayer?.setSurface(null)
                                        } catch (_: Exception) {
                                        }
                                        activeSurface?.release()
                                        activeSurface = null
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Smooth auto-hiding cinematic scrim + central transport overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = overlayVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ObsidianBlack.copy(alpha = 0.55f),
                                        ObsidianBlack.copy(alpha = 0.25f),
                                        ObsidianBlack.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    ) {
                        // Top Overlay Badges (Audio Track Indicator + Title)
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObsidianBlack.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, StatusReady.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = StatusReady,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = audioBadgeLabel ?: stringResource(R.string.player_original_audio_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusReady
                                    )
                                }
                            }

                            if (isFullscreen) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ObsidianBlack.copy(alpha = 0.78f)
                                ) {
                                    Text(
                                        text = videoTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Central Skip -10s / Large Play-Pause / Skip +10s Controls
                        if (isPrepared && !isBuffering) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalArrangement = Arrangement.spacedBy(22.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        interactionTick += 1
                                        seekToMs(
                                            StreamingPlayerEngine.clampSeekPositionMs(
                                                currentMs = currentPositionMs.toLong(),
                                                deltaMs = -StreamingPlayerEngine.SKIP_INTERVAL_MS,
                                                durationMs = durationMs.toLong()
                                            )
                                        )
                                    },
                                    shape = CircleShape,
                                    color = ObsidianBlack.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .size(50.dp)
                                        .testTag("video_player_skip_back_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Replay10,
                                            contentDescription = stringResource(R.string.player_skip_back_10),
                                            tint = GlowCyan,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { togglePlayPause() },
                                    shape = CircleShape,
                                    color = ElectricViolet.copy(alpha = 0.92f),
                                    border = BorderStroke(1.5.dp, GlowCyan.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .size(64.dp)
                                        .testTag("video_player_center_play_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(
                                                if (isPlaying) R.string.player_pause else R.string.player_play
                                            ),
                                            tint = TextPrimary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        interactionTick += 1
                                        seekToMs(
                                            StreamingPlayerEngine.clampSeekPositionMs(
                                                currentMs = currentPositionMs.toLong(),
                                                deltaMs = StreamingPlayerEngine.SKIP_INTERVAL_MS,
                                                durationMs = durationMs.toLong()
                                            )
                                        )
                                    },
                                    shape = CircleShape,
                                    color = ObsidianBlack.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .size(50.dp)
                                        .testTag("video_player_skip_forward_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Forward10,
                                            contentDescription = stringResource(R.string.player_skip_forward_10),
                                            tint = GlowCyan,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Loading / Buffering indicator (real MediaPlayer states only)
                if ((!isPrepared || isBuffering) && errorMessage == null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("video_player_buffering_indicator")
                    ) {
                        CircularProgressIndicator(
                            color = ElectricCyan,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (!isPrepared) "Connecting stream..." else "Buffering...",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowCyan
                        )
                    }
                }

                // Part 7 + Part 10: Synchronized Live Subtitle Overlay
                if (subtitleDisplayMode != SubtitleDisplayMode.NO_SUBTITLES && subtitleCues.isNotEmpty()) {
                    val activePositionMs = if (isSeeking) {
                        (seekSliderPosition * durationMs).toLong()
                    } else {
                        currentPositionMs.toLong()
                    }
                    val activeText = remember(subtitleCues, activePositionMs, subtitleDisplayMode) {
                        SubtitleEngine.activeCuesAt(subtitleCues, activePositionMs)
                            .mapNotNull { cue ->
                                SubtitleEngine.renderCueDisplayText(cue, subtitleDisplayMode)
                                    .takeIf { it.isNotBlank() }
                            }
                            .joinToString("\n")
                    }
                    if (activeText.isNotBlank()) {
                        val overlayAlignment = when (subtitleAppearance.position) {
                            SubtitlePosition.TOP -> Alignment.TopCenter
                            SubtitlePosition.MIDDLE -> Alignment.Center
                            SubtitlePosition.BOTTOM -> Alignment.BottomCenter
                        }
                        val textAlign = when (subtitleAppearance.alignment) {
                            SubtitleAlignment.LEFT -> TextAlign.Start
                            SubtitleAlignment.CENTER -> TextAlign.Center
                            SubtitleAlignment.RIGHT -> TextAlign.End
                        }
                        val fontFamily = when (subtitleAppearance.fontStyle) {
                            SubtitleFontStyle.SANS_SERIF, SubtitleFontStyle.BOLD_CINEMA -> FontFamily.SansSerif
                            SubtitleFontStyle.SERIF -> FontFamily.Serif
                            SubtitleFontStyle.MONOSPACE -> FontFamily.Monospace
                        }
                        val fontWeight = when (subtitleAppearance.fontStyle) {
                            SubtitleFontStyle.BOLD_CINEMA -> FontWeight.Bold
                            else -> FontWeight.Medium
                        }
                        Box(
                            modifier = Modifier
                                .align(overlayAlignment)
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 14.dp,
                                    vertical = if (subtitleAppearance.position == SubtitlePosition.TOP) 48.dp else 14.dp
                                ),
                            contentAlignment = when (subtitleAppearance.alignment) {
                                SubtitleAlignment.LEFT -> Alignment.CenterStart
                                SubtitleAlignment.CENTER -> Alignment.Center
                                SubtitleAlignment.RIGHT -> Alignment.CenterEnd
                            }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = subtitleAppearance.backgroundOpacity.coerceIn(0f, 1f)),
                                modifier = Modifier.testTag("video_player_subtitle_overlay")
                            ) {
                                Text(
                                    text = activeText,
                                    color = Color(subtitleAppearance.textColorArgb),
                                    fontSize = subtitleAppearance.fontSizeSp.coerceIn(12f, 32f).sp,
                                    fontFamily = fontFamily,
                                    fontWeight = fontWeight,
                                    textAlign = textAlign,
                                    lineHeight = (subtitleAppearance.fontSizeSp * 1.28f).sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Studio Transport Controls Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyCard)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Seek Bar + Real Buffered Progress Track
            val sliderValue = if (isSeeking) {
                seekSliderPosition
            } else {
                if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (bufferedPercent in 1..99 && StreamingPlayerEngine.isRemoteHttpUrl(videoUriString)) {
                    LinearProgressIndicator(
                        progress = { bufferedPercent / 100f },
                        color = ElectricCyan.copy(alpha = 0.35f),
                        trackColor = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                Slider(
                    value = sliderValue,
                    onValueChange = { fraction ->
                        isSeeking = true
                        controlsVisible = true
                        seekSliderPosition = fraction
                    },
                    onValueChangeFinished = {
                        val targetMs = (seekSliderPosition * durationMs).toLong()
                        seekToMs(targetMs)
                        isSeeking = false
                        interactionTick += 1
                    },
                    enabled = isPrepared && durationMs > 0,
                    colors = SliderDefaults.colors(
                        thumbColor = GlowCyan,
                        activeTrackColor = ElectricViolet,
                        inactiveTrackColor = NavyBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_player_seek_bar")
                )
            }

            // Primary Transport Row: Play/Pause, Skip ±10s, Timecode, Speed, Fullscreen
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = { togglePlayPause() },
                        shape = CircleShape,
                        color = ElectricViolet,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (isPlaying) R.string.player_pause else R.string.player_play
                                ),
                                tint = TextPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            interactionTick += 1
                            seekToMs(
                                StreamingPlayerEngine.clampSeekPositionMs(
                                    currentMs = currentPositionMs.toLong(),
                                    deltaMs = -StreamingPlayerEngine.SKIP_INTERVAL_MS,
                                    durationMs = durationMs.toLong()
                                )
                            )
                        },
                        enabled = isPrepared && durationMs > 0,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_player_bar_skip_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.player_skip_back_10),
                            tint = if (isPrepared) GlowCyan else TextSecondary
                        )
                    }

                    IconButton(
                        onClick = {
                            interactionTick += 1
                            seekToMs(
                                StreamingPlayerEngine.clampSeekPositionMs(
                                    currentMs = currentPositionMs.toLong(),
                                    deltaMs = StreamingPlayerEngine.SKIP_INTERVAL_MS,
                                    durationMs = durationMs.toLong()
                                )
                            )
                        },
                        enabled = isPrepared && durationMs > 0,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_player_bar_skip_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.player_skip_forward_10),
                            tint = if (isPrepared) GlowCyan else TextSecondary
                        )
                    }

                    val displayedPosition = if (isSeeking) {
                        (seekSliderPosition * durationMs).toLong()
                    } else {
                        currentPositionMs.toLong()
                    }
                    Text(
                        text = "${formatDurationMillis(displayedPosition)} / ${formatDurationMillis(durationMs.toLong())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        modifier = Modifier.testTag("video_player_duration_text")
                    )
                }

                // Right: Playback Speed Menu + Fullscreen
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        OutlinedButton(
                            onClick = { speedMenuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("video_player_speed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = stringResource(R.string.player_playback_speed),
                                tint = GlowCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = StreamingPlayerEngine.formatSpeedLabel(playbackSpeed),
                                style = MaterialTheme.typography.labelMedium,
                                color = GlowCyan
                            )
                        }
                        DropdownMenu(
                            expanded = speedMenuExpanded,
                            onDismissRequest = { speedMenuExpanded = false },
                            modifier = Modifier.background(NavyCardElevated)
                        ) {
                            StreamingPlayerEngine.SUPPORTED_PLAYBACK_SPEEDS.forEach { speedOption ->
                                val isSelected = speedOption == playbackSpeed
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = StreamingPlayerEngine.formatSpeedLabel(speedOption),
                                            color = if (isSelected) GlowCyan else TextPrimary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        playbackSpeed = speedOption
                                        speedMenuExpanded = false
                                        applyPlaybackSpeed(mediaPlayer, speedOption, resumeIfPlaying = isPlaying)
                                        onSpeedUpdated(speedOption)
                                    },
                                    modifier = Modifier.testTag("video_player_speed_option_${speedOption}")
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val currentPos = try {
                                mediaPlayer?.currentPosition ?: currentPositionMs
                            } catch (_: Exception) {
                                currentPositionMs
                            }
                            val playing = try {
                                mediaPlayer?.isPlaying == true
                            } catch (_: Exception) {
                                false
                            }
                            onStateSnapshot(currentPos, volume, isMuted, playing, playbackSpeed)
                            onToggleFullscreen()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_player_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) {
                                Icons.Rounded.FullscreenExit
                            } else {
                                Icons.Rounded.Fullscreen
                            },
                            contentDescription = stringResource(
                                if (isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen
                            ),
                            tint = TextPrimary
                        )
                    }
                }
            }

            // Secondary Compact Row: Volume Mute/Unmute + Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        applyVolume(mediaPlayer, volume, isMuted)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_player_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted || volume == 0f) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = stringResource(
                            if (isMuted) R.string.player_unmute else R.string.player_mute
                        ),
                        tint = if (isMuted) TextSecondary else GlowCyan
                    )
                }

                Slider(
                    value = if (isMuted) 0f else volume,
                    onValueChange = { newVol ->
                        volume = newVol
                        if (newVol > 0f && isMuted) isMuted = false
                        applyVolume(mediaPlayer, newVol, isMuted)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCyan,
                        activeTrackColor = ElectricCyan,
                        inactiveTrackColor = NavyBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("video_player_volume_slider")
                )

                Text(
                    text = if (isMuted) "0%" else "${(volume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMuted) TextSecondary else GlowCyan,
                    modifier = Modifier.width(38.dp),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun decodeMediaPlayerError(what: Int, extra: Int): String {
    val reason = when (extra) {
        MediaPlayer.MEDIA_ERROR_IO -> "Network or file read error (MEDIA_ERROR_IO). Check connectivity, auth token, or file permissions."
        MediaPlayer.MEDIA_ERROR_MALFORMED -> "Video container or stream is malformed (MEDIA_ERROR_MALFORMED)."
        MediaPlayer.MEDIA_ERROR_UNSUPPORTED -> "Video/audio codec is unsupported on this device (MEDIA_ERROR_UNSUPPORTED)."
        MediaPlayer.MEDIA_ERROR_TIMED_OUT -> "Streaming connection timed out (MEDIA_ERROR_TIMED_OUT)."
        else -> when (what) {
            MediaPlayer.MEDIA_ERROR_SERVER_DIED -> "Android media service restarted unexpectedly."
            else -> "Unable to play this video source (code $what/$extra). Verify file access or streaming URL."
        }
    }
    return "Playback Error: $reason"
}
