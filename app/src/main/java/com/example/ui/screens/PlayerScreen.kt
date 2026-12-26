package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Rect
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionDisabled
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.SourceType
import com.example.data.local.VideoEntity
import com.example.media.KiddoFlixAudioService
import com.example.ui.components.CalmBreakOverlay
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.theme.BedtimeCanvas
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.MutedNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.SoftBlueLight
import com.example.ui.theme.WarmYellow
import com.example.ui.viewmodel.PlayerUiState
import com.example.util.PipController
import com.example.util.formatDuration
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    uiState: PlayerUiState,
    isScreenPinned: Boolean,
    onToggleScreenPin: () -> Unit,
    onBack: () -> Unit,
    onParentUnlock: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleAutoPlay: () -> Unit,
    onSaveProgress: (videoId: Long, positionMs: Long, durationMs: Long) -> Unit,
    onRecordWatchedSeconds: (Int) -> Unit,
    modifier: Modifier = Modifier,
    initialFullscreen: Boolean = false,
    isInPipMode: Boolean = false,
    pipCommandEvent: Pair<Long, Int>? = null,
    onConsumePipCommand: () -> Unit = {},
    onRegisterPipCallbacks: ((() -> PictureInPictureParams?)?, () -> Boolean) -> Unit = { _, _ -> },
    onEnterPip: (PictureInPictureParams) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onSetDefaultSleepTimer: (Int) -> Unit = {},
    onVideoFinished: () -> Boolean = { false },
    onToggleLoopOne: () -> Unit = {},
    onToggleShuffle: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val hostView = LocalView.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val isPipSupported = remember { PipController.isPipSupported(context) }

    var isFullscreen by remember(initialFullscreen) { mutableStateOf(initialFullscreen) }
    var useZoomFill by remember { mutableStateOf(false) }
    var showVideoOverlayControls by remember { mutableStateOf(true) }
    var controlsInteractionTick by remember { mutableIntStateOf(0) }
    var isTouchLocked by remember { mutableStateOf(false) }
    var isAudioBedtimeMode by remember { mutableStateOf(false) }
    var selectedSleepMinutes by remember {
        mutableIntStateOf(uiState.parentSettings.defaultSleepTimerMinutes)
    }
    var sleepTimerRemainingSec by remember { mutableStateOf<Int?>(null) }
    var isFadingOut by remember { mutableStateOf(false) }
    var preFadeStreamVolume by remember { mutableIntStateOf(-1) }
    var videoAspectWidth by remember { mutableIntStateOf(16) }
    var videoAspectHeight by remember { mutableIntStateOf(9) }
    var videoSourceRect by remember { mutableStateOf<Rect?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Media playback works gracefully whether or not notification permission is granted */ }

    val ytController = remember { YouTubePlaybackController() }
    var isPlaying by remember { mutableStateOf(true) }
    var ytLoadState by remember { mutableStateOf(YouTubePlayerLoadState.FETCHING) }
    var ytFetchProgress by remember { mutableIntStateOf(0) }
    var seekLockUntilMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var bufferedPercent by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var exoPlaybackState by remember { mutableIntStateOf(Player.STATE_BUFFERING) }
    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    var hasVideoTrack by remember { mutableStateOf(true) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var captionsEnabled by remember { mutableStateOf(false) }
    var showSpeedPicker by remember { mutableStateOf(false) }
    var showSliders by remember { mutableStateOf(false) }
    var exoErrorMessage by remember { mutableStateOf<String?>(null) }

    val bumpControlsTimer: () -> Unit = {
        showVideoOverlayControls = true
        controlsInteractionTick += 1
    }

    var volumeLevel by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var brightnessLevel by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (current < 0f) 0.7f else current)
    }

    val currentVideo = uiState.currentVideo
    val lifecycleOwner = LocalLifecycleOwner.current

    // Hide system bars for true edge-to-edge fullscreen and restore them on exit
    LaunchedEffect(isFullscreen) {
        activity?.window?.let { window ->
            val insetsController = WindowCompat.getInsetsController(window, hostView)
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
                showVideoOverlayControls = true
                controlsInteractionTick += 1
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                useZoomFill = false
            }
        }
    }

    // Handle hardware/gesture back press safely (block while touch-locked or in Bedtime Audio Mode)
    BackHandler {
        when {
            isTouchLocked || isAudioBedtimeMode -> {
                /* Swallow accidental toddler back gestures; use Hold-to-Unlock / Hold-to-Exit */
            }
            isFullscreen -> {
                isFullscreen = false
                showSliders = false
                showSpeedPicker = false
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            else -> onBack()
        }
    }

    // Restore orientation, system bars, screen brightness, audio service, and PiP state when leaving player
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            KiddoFlixAudioService.stop(context)
            onRegisterPipCallbacks(null, { false })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    activity?.setPictureInPictureParams(
                        PictureInPictureParams.Builder()
                            .setAutoEnterEnabled(false)
                            .build()
                    )
                }
            }
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, hostView)
                    .show(WindowInsetsCompat.Type.systemBars())
                val attrs = window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attrs
            }
        }
    }

    // Screen-time & bedtime gate — always enforce cleanly even after PiP or Bedtime Audio Mode
    if (uiState.isBedtimeLocked || uiState.isTimeLimitReached) {
        LaunchedEffect(Unit) {
            isAudioBedtimeMode = false
            sleepTimerRemainingSec = null
            KiddoFlixAudioService.stop(context)
            onRegisterPipCallbacks(null, { false })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    activity?.setPictureInPictureParams(
                        PictureInPictureParams.Builder()
                            .setAutoEnterEnabled(false)
                            .build()
                    )
                }
            }
            activity?.window?.let { window ->
                val attrs = window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attrs
            }
        }
        CalmBreakOverlay(
            isBedtime = uiState.isBedtimeLocked,
            onParentUnlockClick = onParentUnlock,
            onBackHomeClick = onBack,
            modifier = modifier
        )
        return
    }

    // Track watched seconds while actively playing
    LaunchedEffect(currentVideo?.id, isPlaying) {
        if (currentVideo == null || !isPlaying) return@LaunchedEffect
        var elapsed = 0
        while (true) {
            delay(1000L)
            elapsed += 1
            if (elapsed >= 5) {
                onRecordWatchedSeconds(elapsed)
                elapsed = 0
            }
        }
    }

    if (uiState.isLoading || currentVideo == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(DarkNavy),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.isLoading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator(
                        color = WarmYellow,
                        trackColor = PureWhite.copy(alpha = 0.18f),
                        strokeWidth = 4.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Loading video…",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Text(
                        text = "Getting your show ready!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite.copy(alpha = 0.72f)
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Text("Video not found", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = SoftBlue)) {
                        Text("Back Home")
                    }
                }
            }
        }
        return
    }

    val isLocalVideo = currentVideo.parsedSourceType != SourceType.YOUTUBE

    // Reset per-video loading/buffering indicators when switching queue items
    LaunchedEffect(currentVideo.id) {
        positionMs = currentVideo.lastPositionMs.coerceAtLeast(0L)
        bufferedPositionMs = 0L
        bufferedPercent = 0
        durationMs = currentVideo.durationMs.coerceAtLeast(0L)
        exoPlaybackState = Player.STATE_BUFFERING
        hasRenderedFirstFrame = false
        hasVideoTrack = true
        exoErrorMessage = null
        ytLoadState = YouTubePlayerLoadState.FETCHING
        ytFetchProgress = 0
        seekLockUntilMs = 0L
        videoAspectWidth = 16
        videoAspectHeight = 9
        isPlaying = !isLocalVideo
    }

    // ExoPlayer instance strictly for local SAF and downloaded offline videos
    val exoPlayer = remember(currentVideo.id, isLocalVideo) {
        if (!isLocalVideo || uiState.isLocalFileMissing || currentVideo.localUri.isNullOrBlank()) {
            null
        } else {
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            ExoPlayer.Builder(context)
                .setAudioAttributes(audioAttrs, true)
                .setHandleAudioBecomingNoisy(true)
                .build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.parse(currentVideo.localUri)))
                    prepare()
                    if (currentVideo.lastPositionMs > 2000L) {
                        seekTo(currentVideo.lastPositionMs)
                    }
                    playWhenReady = true
                }
        }
    }

    // Pause cleanly when app moves to background, except during PiP or offline Bedtime Audio Mode
    DisposableEffect(lifecycleOwner, exoPlayer, isLocalVideo, isInPipMode, isAudioBedtimeMode) {
        val observer = LifecycleEventObserver { _, event ->
            val keepRunningInBackground = isInPipMode || (isAudioBedtimeMode && isLocalVideo)
            if (event == Lifecycle.Event.ON_PAUSE) {
                if (!keepRunningInBackground) {
                    if (isLocalVideo) {
                        exoPlayer?.pause()
                    } else {
                        ytController.pause()
                    }
                    isPlaying = false
                }
            } else if (event == Lifecycle.Event.ON_STOP) {
                // Closing PiP window triggers ON_STOP; pause then unless offline Bedtime Audio owns playback
                val allowScreenOffAudio = isAudioBedtimeMode && isLocalVideo
                if (!allowScreenOffAudio) {
                    if (isLocalVideo) {
                        exoPlayer?.pause()
                    } else {
                        ytController.pause()
                    }
                    isPlaying = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Attach ExoPlayer listener & save progress on exit
    DisposableEffect(exoPlayer, currentVideo.id) {
        val player = exoPlayer
        if (player == null) {
            onDispose { }
        } else {
            exoErrorMessage = null
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onRenderedFirstFrame() {
                    hasRenderedFirstFrame = true
                    hasVideoTrack = true
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        hasVideoTrack = true
                        videoAspectWidth = videoSize.width
                        videoAspectHeight = videoSize.height
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    exoPlaybackState = playbackState
                    if (playbackState == Player.STATE_READY) {
                        durationMs = player.duration.coerceAtLeast(0L)
                        // Check whether the local media actually has a video track.
                        val hasAnyVideo = player.currentTracks.groups.any { group ->
                            group.type == C.TRACK_TYPE_VIDEO && group.isSelected
                        }
                        if (!hasAnyVideo && player.videoSize.width == 0) {
                            hasVideoTrack = false
                        }
                    } else if (playbackState == Player.STATE_ENDED) {
                        onSaveProgress(currentVideo.id, 0L, player.duration.coerceAtLeast(0L))
                        val handledByGrace = onVideoFinished()
                        if (!handledByGrace) {
                            when {
                                uiState.isLoopingOne -> {
                                    positionMs = 0L
                                    player.seekTo(0L)
                                    player.play()
                                    isPlaying = true
                                }
                                uiState.autoPlayNext && uiState.hasNext -> onNext()
                                else -> isPlaying = false
                            }
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    exoErrorMessage = "This video file couldn't be played on this device."
                }
            }
            player.addListener(listener)
            onDispose {
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.coerceAtLeast(0L)
                onSaveProgress(currentVideo.id, pos, dur)
                KiddoFlixAudioService.detachIfMatches(context, player)
                player.removeListener(listener)
                player.release()
            }
        }
    }

    // Apply playback speed & subtitle preference to ExoPlayer
    LaunchedEffect(exoPlayer, playbackSpeed, captionsEnabled) {
        exoPlayer?.setPlaybackSpeed(playbackSpeed)
        exoPlayer?.let { player ->
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !captionsEnabled)
                .build()
        }
    }

    // Poll ExoPlayer progress & buffer state, saving every 4 seconds
    LaunchedEffect(exoPlayer, currentVideo.id) {
        val player = exoPlayer ?: return@LaunchedEffect
        var tick = 0
        while (true) {
            if (!isDraggingSlider) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L)
                bufferedPercent = player.bufferedPercentage.coerceIn(0, 100)
                val d = player.duration
                if (d > 0L) durationMs = d
            }
            tick++
            if (tick % 8 == 0 && player.isPlaying) {
                onSaveProgress(currentVideo.id, player.currentPosition, player.duration.coerceAtLeast(0L))
            }
            delay(500L)
        }
    }

    // Derived loading/fetching indicator state for both ExoPlayer and YouTube
    val isPlayerBusy = if (isLocalVideo) {
        exoErrorMessage == null && !uiState.isLocalFileMissing &&
            (exoPlaybackState == Player.STATE_BUFFERING ||
                (exoPlaybackState == Player.STATE_IDLE && exoPlayer != null) ||
                (!hasRenderedFirstFrame && hasVideoTrack))
    } else {
        ytLoadState == YouTubePlayerLoadState.FETCHING ||
            ytLoadState == YouTubePlayerLoadState.LOADING ||
            ytLoadState == YouTubePlayerLoadState.BUFFERING
    }
    val busyStatusLabel = when {
        !isLocalVideo && ytLoadState == YouTubePlayerLoadState.FETCHING -> {
            if (ytFetchProgress in 1..99) "Fetching $ytFetchProgress%" else "Fetching…"
        }
        !isLocalVideo && ytLoadState == YouTubePlayerLoadState.BUFFERING -> "Buffering…"
        isLocalVideo && hasRenderedFirstFrame && exoPlaybackState == Player.STATE_BUFFERING -> {
            if (bufferedPercent in 1..99) "Buffering $bufferedPercent%" else "Buffering…"
        }
        else -> "Loading…"
    }

    // Auto-hide video overlay controls after 3.5s of inactivity while actively playing
    LaunchedEffect(
        showVideoOverlayControls,
        controlsInteractionTick,
        isPlaying,
        isDraggingSlider,
        isPlayerBusy,
        showSpeedPicker,
        showSliders,
        isTouchLocked,
        isFullscreen
    ) {
        if (showVideoOverlayControls && isPlaying && !isDraggingSlider && !isPlayerBusy &&
            !showSpeedPicker && !showSliders && !isTouchLocked
        ) {
            delay(3500L)
            showVideoOverlayControls = false
        }
    }

    // Shared seek / play-pause helpers for both overlay and portrait controls
    val togglePlayPauseAction: () -> Unit = {
        bumpControlsTimer()
        if (exoPlayer != null) {
            if (exoPlayer.isPlaying) {
                exoPlayer.pause()
                isPlaying = false
            } else {
                exoPlayer.play()
                isPlaying = true
            }
        } else {
            if (isPlaying) {
                ytController.pause()
                isPlaying = false
            } else {
                ytController.play()
                isPlaying = true
            }
        }
    }
    val rewind10Action: () -> Unit = {
        bumpControlsTimer()
        val currentPos = if (isLocalVideo && exoPlayer != null) exoPlayer.currentPosition else positionMs
        val target = (currentPos - 10_000L).coerceAtLeast(0L)
        seekLockUntilMs = System.currentTimeMillis() + 1000L
        positionMs = target
        if (isLocalVideo && exoPlayer != null) {
            exoPlayer.seekTo(target)
        } else {
            ytController.seekTo(target / 1000f)
        }
    }
    val forward10Action: () -> Unit = {
        bumpControlsTimer()
        val maxDur = if (isLocalVideo && exoPlayer != null) exoPlayer.duration.coerceAtLeast(0L) else durationMs
        val currentPos = if (isLocalVideo && exoPlayer != null) exoPlayer.currentPosition else positionMs
        val target = (currentPos + 10_000L)
            .let { if (maxDur > 0L) it.coerceAtMost(maxDur) else it }
        seekLockUntilMs = System.currentTimeMillis() + 1000L
        positionMs = target
        if (isLocalVideo && exoPlayer != null) {
            exoPlayer.seekTo(target)
        } else {
            ytController.seekTo(target / 1000f)
        }
    }
    val toggleFullscreenAction: () -> Unit = {
        bumpControlsTimer()
        showSliders = false
        showSpeedPicker = false
        if (isFullscreen) {
            isFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            isFullscreen = true
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    val enterBedtimeAudioAction: () -> Unit = {
        showSliders = false
        showSpeedPicker = false
        showVideoOverlayControls = false
        isTouchLocked = false
        if (isFullscreen) {
            isFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (isLocalVideo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        isAudioBedtimeMode = true
        if (selectedSleepMinutes > 0 && sleepTimerRemainingSec == null) {
            sleepTimerRemainingSec = selectedSleepMinutes * 60
        }
    }

    val exitBedtimeAudioAction: () -> Unit = {
        isAudioBedtimeMode = false
        isFadingOut = false
        exoPlayer?.volume = 1f
        if (preFadeStreamVolume >= 0) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, preFadeStreamVolume, 0)
            preFadeStreamVolume = -1
        }
        KiddoFlixAudioService.stop(context)
    }

    val selectSleepTimerAction: (Int) -> Unit = { minutes ->
        selectedSleepMinutes = minutes
        onSetDefaultSleepTimer(minutes)
        isFadingOut = false
        exoPlayer?.volume = 1f
        if (preFadeStreamVolume >= 0) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, preFadeStreamVolume, 0)
            preFadeStreamVolume = -1
        }
        sleepTimerRemainingSec = if (minutes > 0) minutes * 60 else null
    }

    // Apply ultra-dim brightness & manage offline MediaSessionService while in Bedtime Audio Mode
    LaunchedEffect(isAudioBedtimeMode, isLocalVideo, exoPlayer, currentVideo.id) {
        if (isAudioBedtimeMode) {
            activity?.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = 0.04f
                win.attributes = attrs
                if (isLocalVideo && exoPlayer != null) {
                    // Allow screen to turn off while offline story audio continues in foreground service
                    win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    // Keep screen on (ultra-dimmed) so YouTube audio remains policy-compliant
                    win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            if (isLocalVideo && exoPlayer != null) {
                KiddoFlixAudioService.updateTitle(context, exoPlayer, currentVideo.title)
            } else {
                KiddoFlixAudioService.stop(context)
            }
        } else {
            KiddoFlixAudioService.stop(context)
            activity?.window?.let { win ->
                win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val attrs = win.attributes
                attrs.screenBrightness = brightnessLevel.coerceIn(0.05f, 1f)
                win.attributes = attrs
            }
        }
    }

    // Sleep Timer countdown with gentle 10-second linear fade-out
    LaunchedEffect(isAudioBedtimeMode, sleepTimerRemainingSec != null, isPlaying, isLocalVideo, exoPlayer) {
        if (!isAudioBedtimeMode || sleepTimerRemainingSec == null || !isPlaying) return@LaunchedEffect
        while (true) {
            val remaining = sleepTimerRemainingSec ?: break
            if (remaining <= 0) {
                if (isLocalVideo && exoPlayer != null) {
                    exoPlayer.pause()
                    onSaveProgress(currentVideo.id, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                    exoPlayer.volume = 1f
                } else {
                    ytController.pause()
                    onSaveProgress(currentVideo.id, positionMs, durationMs)
                }
                if (preFadeStreamVolume >= 0) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, preFadeStreamVolume, 0)
                    preFadeStreamVolume = -1
                }
                isPlaying = false
                isFadingOut = false
                sleepTimerRemainingSec = null
                KiddoFlixAudioService.stop(context)
                onShowMessage("Sleep timer finished — sweet dreams!")
                break
            }
            if (remaining in 1..10) {
                isFadingOut = true
                val factor = (remaining.toFloat() / 10f).coerceIn(0f, 1f)
                if (isLocalVideo && exoPlayer != null) {
                    exoPlayer.volume = factor
                } else {
                    if (preFadeStreamVolume < 0) {
                        preFadeStreamVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    }
                    val targetVol = (preFadeStreamVolume * factor).toInt().coerceIn(0, maxVolume)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                }
            } else {
                isFadingOut = false
            }
            delay(1000L)
            sleepTimerRemainingSec = (sleepTimerRemainingSec ?: 1) - 1
        }
    }

    // Picture-in-Picture availability & live params sync
    val canAutoEnterPip = isPipSupported &&
        isPlaying &&
        !isTouchLocked &&
        !isAudioBedtimeMode &&
        !uiState.isBedtimeLocked &&
        !uiState.isTimeLimitReached &&
        !(isLocalVideo && (uiState.isLocalFileMissing || exoErrorMessage != null))

    val buildCurrentPipParams: () -> PictureInPictureParams? = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isPipSupported) {
            PipController.buildPipParams(
                context = context,
                isPlaying = isPlaying,
                hasNext = uiState.hasNext,
                aspectWidth = videoAspectWidth,
                aspectHeight = videoAspectHeight,
                sourceRectHint = videoSourceRect,
                autoEnterEnabled = canAutoEnterPip
            )
        } else {
            null
        }
    }

    LaunchedEffect(
        isPlaying,
        uiState.hasNext,
        videoAspectWidth,
        videoAspectHeight,
        videoSourceRect,
        canAutoEnterPip
    ) {
        onRegisterPipCallbacks(buildCurrentPipParams, { canAutoEnterPip })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isPipSupported) {
            buildCurrentPipParams()?.let { params ->
                runCatching { activity?.setPictureInPictureParams(params) }
            }
        }
    }

    val enterPipAction: () -> Unit = {
        if (!isPipSupported) {
            onShowMessage("Picture-in-Picture is not supported on this device.")
        } else if (!PipController.isPipAllowedInSettings(context)) {
            onShowMessage(context.getString(R.string.pip_disabled_hint))
        } else {
            showSliders = false
            showSpeedPicker = false
            isTouchLocked = false
            isAudioBedtimeMode = false
            buildCurrentPipParams()?.let { params -> onEnterPip(params) }
        }
    }

    // Handle PiP window Play/Pause & Next RemoteAction broadcasts
    LaunchedEffect(pipCommandEvent?.first) {
        val event = pipCommandEvent ?: return@LaunchedEffect
        when (event.second) {
            PipController.COMMAND_PLAY_PAUSE -> togglePlayPauseAction()
            PipController.COMMAND_NEXT -> if (uiState.hasNext) onNext()
        }
        onConsumePipCommand()
    }

    // Main Player Layout wrapped in Box to support edge-to-edge fullscreen, pure PiP, Bedtime Audio & Touch Lock
    val remainingMins = uiState.parentSettings.remainingMinutesToday
    val showLowTimeWarning = remainingMins != null && remainingMins in 1..5

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                when {
                    isInPipMode || isFullscreen -> androidx.compose.ui.graphics.Color.Black
                    isAudioBedtimeMode -> BedtimeCanvas
                    else -> DarkNavy
                }
            )
            .then(if (isFullscreen || isInPipMode || isAudioBedtimeMode) Modifier else Modifier.systemBarsPadding())
            .testTag("player_screen")
    ) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Top Kid-Friendly Bar (hidden in fullscreen, PiP, and Bedtime Audio Mode)
        if (!isFullscreen && !isInPipMode && !isAudioBedtimeMode) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    if (isFullscreen) {
                        isFullscreen = false
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    } else onBack()
                },
                modifier = Modifier.testTag("player_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = PureWhite,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = currentVideo.title,
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )
            if (isPlayerBusy) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftBlue.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, WarmYellow.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("player_status_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CircularProgressIndicator(
                            color = WarmYellow,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = busyStatusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmYellow
                        )
                    }
                }
            } else if (uiState.isFinishingLastVideo || showLowTimeWarning) {
                val badgeBg = if (uiState.isFinishingLastVideo) CoralAccent else WarmYellow
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeBg,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Time remaining",
                            tint = DarkNavy,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (uiState.isFinishingLastVideo) "Last video" else "${remainingMins}m left",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkNavy
                        )
                    }
                }
            }
            IconButton(
                onClick = { isTouchLocked = true },
                modifier = Modifier.testTag("player_touch_lock_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = "Lock screen touches",
                    tint = PureWhite,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("player_favorite_button")
            ) {
                Icon(
                    imageVector = if (currentVideo.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (currentVideo.isFavorite) CoralAccent else PureWhite,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = onToggleScreenPin,
                modifier = Modifier.testTag("player_pin_button")
            ) {
                Icon(
                    imageVector = if (isScreenPinned) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = if (isScreenPinned) "Unpin app" else "Pin app for kid safety",
                    tint = if (isScreenPinned) WarmYellow else PureWhite,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        }

        // Video Playback Area (100% full screen in landscape fullscreen or PiP, 16:9 in portrait)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        isFullscreen || isInPipMode -> Modifier.fillMaxSize()
                        else -> Modifier.aspectRatio(16f / 9f)
                    }
                )
                .background(androidx.compose.ui.graphics.Color.Black)
                .onGloballyPositioned { coords ->
                    if (!isInPipMode && !isAudioBedtimeMode) {
                        val b = coords.boundsInWindow()
                        videoSourceRect = Rect(
                            b.left.toInt(),
                            b.top.toInt(),
                            b.right.toInt(),
                            b.bottom.toInt()
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                isLocalVideo && (uiState.isLocalFileMissing || exoErrorMessage != null) -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Missing file",
                            tint = CoralAccent,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = exoErrorMessage
                                ?: "This device video file could not be opened. Permission may have been revoked or the file was moved.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = PureWhite,
                            textAlign = TextAlign.Center
                        )
                        if (!uiState.isLocalFileMissing && exoPlayer != null) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    exoErrorMessage = null
                                    exoPlaybackState = Player.STATE_BUFFERING
                                    hasRenderedFirstFrame = false
                                    exoPlayer.prepare()
                                    exoPlayer.play()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SoftBlue),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry playback",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Retry", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                isLocalVideo && exoPlayer != null -> {
                    // TextureView-backed PlayerView avoids SurfaceView black-screen / audio-only issues in Compose
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("exo_player_view"),
                        factory = { ctx ->
                            (LayoutInflater.from(ctx)
                                .inflate(R.layout.kiddo_player_view, null, false) as PlayerView)
                                .apply {
                                    useController = false
                                    keepScreenOn = true
                                    player = exoPlayer
                                }
                        },
                        update = { view ->
                            if (view.player !== exoPlayer) {
                                view.player = exoPlayer
                            }
                            view.resizeMode = if (isFullscreen && useZoomFill) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        onRelease = { view ->
                            view.player = null
                        }
                    )

                    // Audio-only local file visual card (prevents empty black box)
                    if (!hasVideoTrack && exoPlaybackState == Player.STATE_READY) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            VideoThumbnailImage(
                                thumbnailUri = currentVideo.thumbnailUri,
                                contentDescription = currentVideo.title,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(DarkNavy.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = DarkNavy.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, WarmYellow.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = "Audio track",
                                            tint = WarmYellow
                                        )
                                        Text(
                                            text = "Audio Playing",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PureWhite
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Thumbnail behind spinner before first frame renders
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !hasRenderedFirstFrame && hasVideoTrack,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            VideoThumbnailImage(
                                thumbnailUri = currentVideo.thumbnailUri,
                                contentDescription = "Loading video preview",
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(DarkNavy.copy(alpha = 0.5f))
                            )
                        }
                    }

                    // Loading / Buffering indicator pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isPlayerBusy,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = DarkNavy.copy(alpha = 0.88f),
                            border = BorderStroke(1.5.dp, WarmYellow.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("player_loading_overlay")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = WarmYellow,
                                    trackColor = PureWhite.copy(alpha = 0.2f),
                                    strokeWidth = 3.5.dp,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = if (!hasRenderedFirstFrame) "Loading video…"
                                    else if (bufferedPercent in 1..99) "Buffering… $bufferedPercent%"
                                    else "Buffering…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
                !currentVideo.youtubeId.isNullOrBlank() -> {
                    val initialStartSeconds = remember(currentVideo.id) {
                        (currentVideo.lastPositionMs / 1000L).toInt().coerceAtLeast(0)
                    }
                    YouTubeEmbedPlayer(
                        youtubeId = currentVideo.youtubeId,
                        startSeconds = initialStartSeconds,
                        controller = ytController,
                        onEnded = {
                            onSaveProgress(currentVideo.id, 0L, durationMs)
                            val handledByGrace = onVideoFinished()
                            if (!handledByGrace) {
                                when {
                                    uiState.isLoopingOne -> {
                                        seekLockUntilMs = System.currentTimeMillis() + 1200L
                                        positionMs = 0L
                                        ytController.seekTo(0f)
                                        ytController.play()
                                        isPlaying = true
                                    }
                                    uiState.autoPlayNext && uiState.hasNext -> onNext()
                                    else -> isPlaying = false
                                }
                            }
                        },
                        onPositionUpdate = { pos, dur, shouldPersist ->
                            if (dur > 0L) durationMs = dur
                            if (pos >= 0L && !isDraggingSlider && System.currentTimeMillis() >= seekLockUntilMs) {
                                positionMs = pos
                                if (shouldPersist) {
                                    onSaveProgress(currentVideo.id, pos, if (dur > 0L) dur else durationMs)
                                }
                            }
                        },
                        onPlayingChanged = { playing -> isPlaying = playing },
                        onLoadStateChanged = { state, fetchPct ->
                            ytLoadState = state
                            ytFetchProgress = fetchPct
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Transparent tap-catcher to toggle auto-hiding overlay controls on the video screen
            if (!isInPipMode && !isAudioBedtimeMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isTouchLocked) {
                        detectTapGestures(
                            onTap = {
                                if (!isTouchLocked) {
                                    if (showVideoOverlayControls) {
                                        showVideoOverlayControls = false
                                        showSliders = false
                                        showSpeedPicker = false
                                    } else {
                                        bumpControlsTimer()
                                    }
                                }
                            }
                        )
                    }
            )
            }

            // Auto-hiding On-Video Overlay Controls (hidden in PiP and Bedtime Audio Mode)
            androidx.compose.animation.AnimatedVisibility(
                visible = !isInPipMode && !isAudioBedtimeMode && showVideoOverlayControls && !isTouchLocked &&
                    !(isLocalVideo && (uiState.isLocalFileMissing || exoErrorMessage != null)),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isFullscreen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.44f))
                            .displayCutoutPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .testTag("fullscreen_controls_overlay")
                    ) {
                        // Top bar overlay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = toggleFullscreenAction,
                                modifier = Modifier.testTag("fullscreen_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Exit fullscreen",
                                    tint = PureWhite,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = currentVideo.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            if (isPlayerBusy) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = DarkNavy.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, WarmYellow.copy(alpha = 0.6f)),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = WarmYellow,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = busyStatusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmYellow
                                        )
                                    }
                                }
                            } else if (uiState.isFinishingLastVideo || showLowTimeWarning) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (uiState.isFinishingLastVideo) CoralAccent else WarmYellow,
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Timer,
                                            contentDescription = "Time remaining",
                                            tint = DarkNavy,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (uiState.isFinishingLastVideo) "Last video" else "${remainingMins}m left",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DarkNavy
                                        )
                                    }
                                }
                            }
                            if (isLocalVideo) {
                                IconButton(
                                    onClick = {
                                        bumpControlsTimer()
                                        useZoomFill = !useZoomFill
                                    },
                                    modifier = Modifier.testTag("fullscreen_fit_zoom_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FitScreen,
                                        contentDescription = if (useZoomFill) "Fit video" else "Fill screen",
                                        tint = if (useZoomFill) WarmYellow else PureWhite,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            if (isPipSupported) {
                                IconButton(
                                    onClick = enterPipAction,
                                    modifier = Modifier.testTag("fullscreen_pip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = stringResource(R.string.pip_enter),
                                        tint = PureWhite,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = enterBedtimeAudioAction,
                                modifier = Modifier.testTag("fullscreen_bedtime_audio_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = stringResource(R.string.bedtime_audio_mode),
                                    tint = WarmYellow,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    isTouchLocked = true
                                    showVideoOverlayControls = false
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = "Lock screen touches",
                                    tint = PureWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    bumpControlsTimer()
                                    onToggleFavorite()
                                }
                            ) {
                                Icon(
                                    imageVector = if (currentVideo.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (currentVideo.isFavorite) CoralAccent else PureWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    bumpControlsTimer()
                                    onToggleScreenPin()
                                }
                            ) {
                                Icon(
                                    imageVector = if (isScreenPinned) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = if (isScreenPinned) "Unpin app" else "Pin app for kid safety",
                                    tint = if (isScreenPinned) WarmYellow else PureWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        // Center transport controls overlay
                        if (!isPlayerBusy) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        bumpControlsTimer()
                                        onPrevious()
                                    },
                                    enabled = uiState.hasPrevious,
                                    shape = CircleShape,
                                    color = DarkNavy.copy(alpha = if (uiState.hasPrevious) 0.72f else 0.35f),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = "Previous video",
                                            tint = PureWhite.copy(alpha = if (uiState.hasPrevious) 1f else 0.35f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = rewind10Action,
                                    shape = CircleShape,
                                    color = DarkNavy.copy(alpha = 0.72f),
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Replay10,
                                            contentDescription = "Back 10 seconds",
                                            tint = PureWhite,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = togglePlayPauseAction,
                                    shape = CircleShape,
                                    color = CoralAccent,
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = PureWhite,
                                            modifier = Modifier.size(40.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = forward10Action,
                                    shape = CircleShape,
                                    color = DarkNavy.copy(alpha = 0.72f),
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Forward10,
                                            contentDescription = "Forward 10 seconds",
                                            tint = PureWhite,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        bumpControlsTimer()
                                        onNext()
                                    },
                                    enabled = uiState.hasNext,
                                    shape = CircleShape,
                                    color = DarkNavy.copy(alpha = if (uiState.hasNext) 0.72f else 0.35f),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = "Next video",
                                            tint = PureWhite.copy(alpha = if (uiState.hasNext) 1f else 0.35f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom scrub bar & quick pills overlay
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Inline Sound/Brightness popover in fullscreen
                            if (showSliders) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = DarkNavy.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.16f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Volume", tint = WarmYellow)
                                            Slider(
                                                value = volumeLevel,
                                                onValueChange = { v ->
                                                    bumpControlsTimer()
                                                    volumeLevel = v
                                                    val target = (v * maxVolume).toInt().coerceIn(0, maxVolume)
                                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                                },
                                                colors = SliderDefaults.colors(
                                                    thumbColor = WarmYellow,
                                                    activeTrackColor = WarmYellow,
                                                    inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.BrightnessHigh, contentDescription = "Brightness", tint = SoftBlue)
                                            Slider(
                                                value = brightnessLevel,
                                                onValueChange = { b ->
                                                    bumpControlsTimer()
                                                    brightnessLevel = b
                                                    activity?.window?.let { win ->
                                                        val lp = win.attributes
                                                        lp.screenBrightness = b.coerceIn(0.05f, 1f)
                                                        win.attributes = lp
                                                    }
                                                },
                                                colors = SliderDefaults.colors(
                                                    thumbColor = SoftBlue,
                                                    activeTrackColor = SoftBlue,
                                                    inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            // Inline Speed selector popover in fullscreen
                            if (showSpeedPicker) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                ) {
                                    listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                                        val selected = playbackSpeed == speed
                                        Surface(
                                            onClick = {
                                                bumpControlsTimer()
                                                playbackSpeed = speed
                                                if (!isLocalVideo) {
                                                    ytController.setSpeed(speed)
                                                }
                                                showSpeedPicker = false
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) WarmYellow else DarkNavy.copy(alpha = 0.85f)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${speed}x",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) DarkNavy else PureWhite
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Scrub bar row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = formatDuration(positionMs).ifEmpty { "0:00" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLocalVideo && durationMs > 0L && bufferedPositionMs > 0L) {
                                        LinearProgressIndicator(
                                            progress = { (bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) },
                                            color = SoftBlue.copy(alpha = 0.55f),
                                            trackColor = PureWhite.copy(alpha = 0.22f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                        )
                                    }
                                    Slider(
                                        value = if (durationMs > 0L) {
                                            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                        } else 0f,
                                        enabled = durationMs > 0L,
                                        onValueChange = { fraction ->
                                            if (durationMs > 0L) {
                                                isDraggingSlider = true
                                                bumpControlsTimer()
                                                positionMs = (fraction * durationMs).toLong()
                                            }
                                        },
                                        onValueChangeFinished = {
                                            if (durationMs > 0L) {
                                                seekLockUntilMs = System.currentTimeMillis() + 1200L
                                                if (isLocalVideo && exoPlayer != null) {
                                                    exoPlayer.seekTo(positionMs)
                                                } else {
                                                    ytController.seekTo(positionMs / 1000f)
                                                }
                                                onSaveProgress(currentVideo.id, positionMs, durationMs)
                                            }
                                            isDraggingSlider = false
                                            bumpControlsTimer()
                                        },
                                        colors = SliderDefaults.colors(
                                            thumbColor = WarmYellow,
                                            activeTrackColor = CoralAccent,
                                            inactiveTrackColor = if (isLocalVideo && bufferedPositionMs > 0L)
                                                androidx.compose.ui.graphics.Color.Transparent
                                            else PureWhite.copy(alpha = 0.3f),
                                            disabledThumbColor = WarmYellow.copy(alpha = 0.45f),
                                            disabledInactiveTrackColor = PureWhite.copy(alpha = 0.2f)
                                        ),
                                        modifier = Modifier.testTag("fullscreen_seek_slider")
                                    )
                                }
                                Text(
                                    text = formatDuration(durationMs).ifEmpty { "--:--" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite
                                )
                            }

                            // Compact fullscreen footer pills
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        bumpControlsTimer()
                                        onToggleLoopOne()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (uiState.isLoopingOne) WarmYellow else DarkNavy.copy(alpha = 0.72f),
                                    modifier = Modifier.testTag("fullscreen_loop_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RepeatOne,
                                            contentDescription = "Loop current video",
                                            tint = if (uiState.isLoopingOne) DarkNavy else PureWhite,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (uiState.isLoopingOne) "Loop" else "Loop Off",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (uiState.isLoopingOne) DarkNavy else PureWhite
                                        )
                                    }
                                }
                                if (uiState.canShuffle) {
                                    Surface(
                                        onClick = {
                                            bumpControlsTimer()
                                            onToggleShuffle()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (uiState.isShuffleEnabled) CoralAccent else DarkNavy.copy(alpha = 0.72f),
                                        modifier = Modifier.testTag("fullscreen_shuffle_toggle")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Shuffle,
                                                contentDescription = "Shuffle playlist",
                                                tint = PureWhite,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (uiState.isShuffleEnabled) "Shuffle" else "Order",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PureWhite
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    onClick = {
                                        bumpControlsTimer()
                                        onToggleAutoPlay()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (uiState.autoPlayNext) SoftBlue else DarkNavy.copy(alpha = 0.72f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.Repeat, contentDescription = "Auto-play", tint = PureWhite, modifier = Modifier.size(16.dp))
                                        Text(if (uiState.autoPlayNext) "Auto" else "Auto Off", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        bumpControlsTimer()
                                        showSpeedPicker = false
                                        showSliders = !showSliders
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (showSliders) SoftBlue else DarkNavy.copy(alpha = 0.72f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Sound and brightness", tint = PureWhite, modifier = Modifier.size(16.dp))
                                        Text("Sound", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        bumpControlsTimer()
                                        showSliders = false
                                        showSpeedPicker = !showSpeedPicker
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (showSpeedPicker) SoftBlue else DarkNavy.copy(alpha = 0.72f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.Speed, contentDescription = "Playback speed", tint = PureWhite, modifier = Modifier.size(16.dp))
                                        Text("${playbackSpeed}x", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                    }
                                }
                                if (isLocalVideo) {
                                    Surface(
                                        onClick = {
                                            bumpControlsTimer()
                                            captionsEnabled = !captionsEnabled
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (captionsEnabled) SoftBlue else DarkNavy.copy(alpha = 0.72f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (captionsEnabled) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionDisabled,
                                                contentDescription = "Subtitles",
                                                tint = PureWhite,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text("CC", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                        }
                                    }
                                }
                                Surface(
                                    onClick = toggleFullscreenAction,
                                    shape = RoundedCornerShape(14.dp),
                                    color = CoralAccent,
                                    modifier = Modifier.testTag("fullscreen_exit_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit fullscreen", tint = PureWhite, modifier = Modifier.size(18.dp))
                                        Text("Exit", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Compact auto-hiding controls directly on top of the portrait 16:9 video frame
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.28f))
                    ) {
                        if (!isPlayerBusy) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = rewind10Action,
                                    shape = CircleShape,
                                    color = DarkNavy.copy(alpha = 0.72f),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Replay10,
                                            contentDescription = "Back 10 seconds",
                                            tint = PureWhite,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = togglePlayPauseAction,
                                    shape = CircleShape,
                                    color = CoralAccent.copy(alpha = 0.92f),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = PureWhite,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = forward10Action,
                                    shape = CircleShape,
                                    color = DarkNavy.copy(alpha = 0.72f),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Forward10,
                                            contentDescription = "Forward 10 seconds",
                                            tint = PureWhite,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Surface(
                            onClick = toggleFullscreenAction,
                            shape = CircleShape,
                            color = DarkNavy.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(48.dp)
                                .testTag("video_overlay_fullscreen_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = PureWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Distraction-Free Controls Panel (hidden in fullscreen, PiP, and Bedtime Audio Mode)
        if (!isFullscreen && !isInPipMode && !isAudioBedtimeMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Progress Slider (full scrubbing for both Local ExoPlayer and YouTube videos)
                Column {
                    Box(contentAlignment = Alignment.Center) {
                        if (isLocalVideo && durationMs > 0L && bufferedPositionMs > 0L) {
                            LinearProgressIndicator(
                                progress = { (bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) },
                                color = SoftBlue.copy(alpha = 0.45f),
                                trackColor = PureWhite.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                        Slider(
                            value = if (durationMs > 0L) {
                                (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f,
                            enabled = durationMs > 0L,
                            onValueChange = { fraction ->
                                if (durationMs > 0L) {
                                    isDraggingSlider = true
                                    positionMs = (fraction * durationMs).toLong()
                                }
                            },
                            onValueChangeFinished = {
                                if (durationMs > 0L) {
                                    seekLockUntilMs = System.currentTimeMillis() + 1200L
                                    if (isLocalVideo && exoPlayer != null) {
                                        exoPlayer.seekTo(positionMs)
                                    } else {
                                        ytController.seekTo(positionMs / 1000f)
                                    }
                                    onSaveProgress(currentVideo.id, positionMs, durationMs)
                                }
                                isDraggingSlider = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = WarmYellow,
                                activeTrackColor = CoralAccent,
                                inactiveTrackColor = if (isLocalVideo && bufferedPositionMs > 0L)
                                    androidx.compose.ui.graphics.Color.Transparent
                                else PureWhite.copy(alpha = 0.25f),
                                disabledThumbColor = WarmYellow.copy(alpha = 0.45f),
                                disabledInactiveTrackColor = PureWhite.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag("player_seek_slider")
                        )
                    }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDuration(positionMs).ifEmpty { "0:00" },
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.8f)
                            )
                            Text(
                                text = formatDuration(durationMs).ifEmpty { "--:--" },
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.8f)
                            )
                        }
                    }

                // Giant Kid-Friendly Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onPrevious,
                        enabled = uiState.hasPrevious,
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = if (uiState.hasPrevious) 0.16f else 0.06f),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("player_prev_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous video",
                                tint = PureWhite.copy(alpha = if (uiState.hasPrevious) 1f else 0.35f),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val currentPos = if (isLocalVideo && exoPlayer != null) exoPlayer.currentPosition else positionMs
                            val target = (currentPos - 10_000L).coerceAtLeast(0L)
                            seekLockUntilMs = System.currentTimeMillis() + 1000L
                            positionMs = target
                            if (isLocalVideo && exoPlayer != null) {
                                exoPlayer.seekTo(target)
                            } else {
                                ytController.seekTo(target / 1000f)
                            }
                        },
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("player_rewind_10_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "Back 10 seconds",
                                tint = PureWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Box(contentAlignment = Alignment.Center) {
                        if (isPlayerBusy) {
                            CircularProgressIndicator(
                                color = WarmYellow,
                                trackColor = WarmYellow.copy(alpha = 0.2f),
                                strokeWidth = 4.dp,
                                modifier = Modifier.size(86.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                if (exoPlayer != null) {
                                    if (exoPlayer.isPlaying) {
                                        exoPlayer.pause()
                                        isPlaying = false
                                    } else {
                                        exoPlayer.play()
                                        isPlaying = true
                                    }
                                } else {
                                    if (isPlaying) {
                                        ytController.pause()
                                        isPlaying = false
                                    } else {
                                        ytController.play()
                                        isPlaying = true
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = CoralAccent,
                            modifier = Modifier
                                .size(76.dp)
                                .testTag("player_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = PureWhite,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            val maxDur = if (isLocalVideo && exoPlayer != null) exoPlayer.duration.coerceAtLeast(0L) else durationMs
                            val currentPos = if (isLocalVideo && exoPlayer != null) exoPlayer.currentPosition else positionMs
                            val target = (currentPos + 10_000L)
                                .let { if (maxDur > 0L) it.coerceAtMost(maxDur) else it }
                            seekLockUntilMs = System.currentTimeMillis() + 1000L
                            positionMs = target
                            if (isLocalVideo && exoPlayer != null) {
                                exoPlayer.seekTo(target)
                            } else {
                                ytController.seekTo(target / 1000f)
                            }
                        },
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("player_forward_10_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = PureWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onNext,
                        enabled = uiState.hasNext,
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = if (uiState.hasNext) 0.16f else 0.06f),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("player_next_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next video",
                                tint = PureWhite.copy(alpha = if (uiState.hasNext) 1f else 0.35f),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // Quick Feature Buttons Row (Auto-play, Volume/Brightness, Speed, Subtitles, Fullscreen)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerPillButton(
                        icon = Icons.Rounded.Repeat,
                        label = if (uiState.autoPlayNext) "Auto On" else "Auto Off",
                        active = uiState.autoPlayNext,
                        onClick = onToggleAutoPlay,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_autoplay_toggle")
                    )
                    PlayerPillButton(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        label = "Sound",
                        active = showSliders,
                        onClick = { showSliders = !showSliders },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_sliders_toggle")
                    )
                    PlayerPillButton(
                        icon = Icons.Rounded.Speed,
                        label = "${playbackSpeed}x",
                        active = showSpeedPicker,
                        onClick = { showSpeedPicker = !showSpeedPicker },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_speed_toggle")
                    )
                    if (isLocalVideo) {
                        PlayerPillButton(
                            icon = if (captionsEnabled) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionDisabled,
                            label = "CC",
                            active = captionsEnabled,
                            onClick = { captionsEnabled = !captionsEnabled },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_cc_toggle")
                        )
                    }
                    PlayerPillButton(
                        icon = Icons.Rounded.Fullscreen,
                        label = "Full",
                        active = false,
                        onClick = {
                            isFullscreen = true
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_fullscreen_button")
                    )
                }

                // Loop Song (Repeat One) & Shuffle Queue Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onToggleLoopOne,
                        shape = RoundedCornerShape(16.dp),
                        color = if (uiState.isLoopingOne) WarmYellow else PureWhite.copy(alpha = 0.1f),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isLoopingOne) WarmYellow else PureWhite.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_loop_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RepeatOne,
                                contentDescription = if (uiState.isLoopingOne) "Turn off loop song" else "Loop this song",
                                tint = if (uiState.isLoopingOne) DarkNavy else PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (uiState.isLoopingOne) "Looping Song" else "Loop Song",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (uiState.isLoopingOne) DarkNavy else PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleShuffle,
                        enabled = uiState.canShuffle,
                        shape = RoundedCornerShape(16.dp),
                        color = if (uiState.isShuffleEnabled) CoralAccent else PureWhite.copy(alpha = if (uiState.canShuffle) 0.1f else 0.05f),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isShuffleEnabled) CoralAccent else PureWhite.copy(alpha = if (uiState.canShuffle) 0.22f else 0.1f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_shuffle_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = if (uiState.isShuffleEnabled) "Turn off shuffle" else "Shuffle playlist",
                                tint = PureWhite.copy(alpha = if (uiState.canShuffle) 1f else 0.42f),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (uiState.isShuffleEnabled) "Shuffled" else "Shuffle",
                                style = MaterialTheme.typography.labelLarge,
                                color = PureWhite.copy(alpha = if (uiState.canShuffle) 1f else 0.42f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Cozy Audio & Multitasking Row (Bedtime Audio Mode + Picture-in-Picture)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = enterBedtimeAudioAction,
                        shape = RoundedCornerShape(16.dp),
                        color = WarmYellow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, WarmYellow.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_bedtime_audio_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(50.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.bedtime_audio_mode),
                                tint = WarmYellow,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.bedtime_audio_mode),
                                style = MaterialTheme.typography.labelLarge,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isPipSupported) {
                        Surface(
                            onClick = enterPipAction,
                            shape = RoundedCornerShape(16.dp),
                            color = SoftBlue.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_pip_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(50.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = stringResource(R.string.pip_enter),
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Mini PiP",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Volume & Brightness Sliders
                AnimatedVisibility(visible = showSliders) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PureWhite.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Volume", tint = WarmYellow)
                                Slider(
                                    value = volumeLevel,
                                    onValueChange = { v ->
                                        volumeLevel = v
                                        val target = (v * maxVolume).toInt().coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = WarmYellow,
                                        activeTrackColor = WarmYellow,
                                        inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.BrightnessHigh, contentDescription = "Brightness", tint = SoftBlue)
                                Slider(
                                    value = brightnessLevel,
                                    onValueChange = { b ->
                                        brightnessLevel = b
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = b.coerceIn(0.05f, 1f)
                                            win.attributes = lp
                                        }
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = SoftBlue,
                                        activeTrackColor = SoftBlue,
                                        inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Speed Selector (Local ExoPlayer & YouTube)
                AnimatedVisibility(visible = showSpeedPicker) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                            val selected = playbackSpeed == speed
                            Surface(
                                onClick = {
                                    playbackSpeed = speed
                                    if (!isLocalVideo) {
                                        ytController.setSpeed(speed)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) WarmYellow else PureWhite.copy(alpha = 0.1f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${speed}x",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) DarkNavy else PureWhite
                                    )
                                }
                            }
                        }
                    }
                }

                // Up Next info pill
                if (uiState.hasNext) {
                    val nextVideo = uiState.queue.getOrNull(uiState.currentIndex + 1)
                    if (nextVideo != null) {
                        Surface(
                            onClick = onNext,
                            shape = RoundedCornerShape(20.dp),
                            color = PureWhite.copy(alpha = 0.08f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Up Next", style = MaterialTheme.typography.labelSmall, color = WarmYellow)
                                    Text(
                                        text = nextVideo.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Play next",
                                    tint = PureWhite
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Audio-Only Bedtime Mode ultra-dim starry overlay (keeps underlying player alive!)
    AnimatedVisibility(
        visible = isAudioBedtimeMode && !isInPipMode,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        BedtimeAudioOverlay(
            title = currentVideo.title,
            isLocalVideo = isLocalVideo,
            isPlaying = isPlaying,
            hasPrevious = uiState.hasPrevious,
            hasNext = uiState.hasNext,
            positionMs = positionMs,
            durationMs = durationMs,
            selectedSleepMinutes = selectedSleepMinutes,
            sleepTimerRemainingSec = sleepTimerRemainingSec,
            isFadingOut = isFadingOut,
            onTogglePlayPause = togglePlayPauseAction,
            onRewind10 = rewind10Action,
            onForward10 = forward10Action,
            onPrevious = onPrevious,
            onNext = onNext,
            onSeekTo = { target ->
                seekLockUntilMs = System.currentTimeMillis() + 1200L
                positionMs = target
                if (isLocalVideo && exoPlayer != null) {
                    exoPlayer.seekTo(target)
                } else {
                    ytController.seekTo(target / 1000f)
                }
                onSaveProgress(currentVideo.id, target, durationMs)
            },
            onSelectSleepTimer = selectSleepTimerAction,
            onExitBedtimeAudio = exitBedtimeAudioAction
        )
    }

    // Gentle 5-minute wind-down & "last video" grace-period reminder
    var hasShownLowTimeBanner by remember(uiState.parentSettings.usageDateKey) { mutableStateOf(false) }
    var hasShownGraceBanner by remember(uiState.parentSettings.usageDateKey) { mutableStateOf(false) }
    var showWindDownBanner by remember { mutableStateOf(false) }

    LaunchedEffect(showLowTimeWarning, uiState.isFinishingLastVideo) {
        when {
            uiState.isFinishingLastVideo && !hasShownGraceBanner -> {
                hasShownGraceBanner = true
                showWindDownBanner = true
                playGentleWindDownChime()
                delay(7000L)
                showWindDownBanner = false
            }
            showLowTimeWarning && !uiState.isFinishingLastVideo && !hasShownLowTimeBanner -> {
                hasShownLowTimeBanner = true
                showWindDownBanner = true
                playGentleWindDownChime()
                delay(7000L)
                showWindDownBanner = false
            }
        }
    }

    WindDownBanner(
        visible = showWindDownBanner && !isInPipMode && !isAudioBedtimeMode && !isTouchLocked,
        isFinishingLastVideo = uiState.isFinishingLastVideo,
        remainingMinutes = remainingMins,
        onDismiss = { showWindDownBanner = false },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
    )

    // Toddler Touch Lock Shield Overlay (blocks stray taps; hold 2s to unlock)
    AnimatedVisibility(visible = isTouchLocked && !isInPipMode && !isAudioBedtimeMode) {
        TouchLockOverlay(onUnlocked = { isTouchLocked = false })
    }
    }
}

@Composable
private fun TouchLockOverlay(
    onUnlocked: () -> Unit
) {
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (!isHolding) {
            holdProgress = 0f
            return@LaunchedEffect
        }
        val stepMs = 40L
        val totalMs = 2000L
        var elapsed = 0L
        while (isHolding && elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            holdProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        }
        if (elapsed >= totalMs) {
            onUnlocked()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkNavy.copy(alpha = 0.25f))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { /* Swallow stray toddler taps */ })
            }
            .testTag("touch_lock_overlay")
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = DarkNavy.copy(alpha = 0.88f),
            border = BorderStroke(1.5.dp, WarmYellow.copy(alpha = 0.7f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isHolding = true
                            tryAwaitRelease()
                            isHolding = false
                        }
                    )
                }
                .testTag("touch_lock_unlock_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp)) {
                    CircularProgressIndicator(
                        progress = { if (isHolding) holdProgress else 0f },
                        color = WarmYellow,
                        trackColor = PureWhite.copy(alpha = 0.2f),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Screen touch locked",
                        tint = WarmYellow,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = if (isHolding) "Keep holding…" else "Hold 2s to Unlock",
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite
                )
            }
        }
    }
}

@Composable
private fun PlayerPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (active) SoftBlue else PureWhite.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) PureWhite else PureWhite.copy(alpha = 0.9f),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite,
                maxLines = 1
            )
        }
    }
}
