package com.example.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.WarmYellow
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay

enum class YouTubePlayerLoadState {
    FETCHING,
    LOADING,
    BUFFERING,
    PLAYING,
    PAUSED,
    ENDED
}

/**
 * Imperative controller for the official YouTube IFrame player wrapper.
 * Supports real play/pause, scrubbing via seekTo, and playback speed changes.
 */
class YouTubePlaybackController {
    internal var player: YouTubePlayer? = null

    fun play() {
        player?.play()
    }

    fun pause() {
        player?.pause()
    }

    fun seekTo(seconds: Float) {
        player?.seekTo(seconds.coerceAtLeast(0f))
    }

    fun setSpeed(speed: Float) {
        val rate = when {
            speed <= 0.75f -> PlayerConstants.PlaybackRate.RATE_0_75
            speed <= 1.0f -> PlayerConstants.PlaybackRate.RATE_1
            speed <= 1.25f -> PlayerConstants.PlaybackRate.RATE_1_25
            speed <= 1.5f -> PlayerConstants.PlaybackRate.RATE_1_5
            else -> PlayerConstants.PlaybackRate.RATE_2
        }
        player?.setPlaybackRate(rate)
    }
}

/**
 * Official YouTube IFrame Embedded Player backed by android-youtube-player (13.0.0).
 * Keeps children inside KiddoFlix by hiding external YouTube chrome controls and links.
 * Never extracts or downloads video streams.
 */
@Composable
fun YouTubeEmbedPlayer(
    youtubeId: String,
    startSeconds: Int,
    controller: YouTubePlaybackController,
    onEnded: () -> Unit,
    onPositionUpdate: (positionMs: Long, durationMs: Long, shouldPersist: Boolean) -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onLoadStateChanged: (YouTubePlayerLoadState, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    var embedError by remember { mutableStateOf<String?>(null) }
    var isPlayerReady by remember { mutableStateOf(false) }
    var retryGeneration by remember { mutableStateOf(0) }
    var loadState by remember { mutableStateOf(YouTubePlayerLoadState.FETCHING) }
    var knownDurationSec by remember { mutableFloatStateOf(0f) }
    var lastLoadedId by remember { mutableStateOf<String?>(null) }
    var lastPersistedAtMs by remember { mutableLongStateOf(0L) }

    val latestYoutubeId by rememberUpdatedState(youtubeId)
    val latestStartSeconds by rememberUpdatedState(startSeconds)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnPositionUpdate by rememberUpdatedState(onPositionUpdate)
    val latestOnPlayingChanged by rememberUpdatedState(onPlayingChanged)
    val latestOnLoadStateChanged by rememberUpdatedState(onLoadStateChanged)

    // Keep parent screen synchronized with current load/buffering state
    LaunchedEffect(loadState) {
        val pct = when (loadState) {
            YouTubePlayerLoadState.FETCHING -> 40
            YouTubePlayerLoadState.LOADING -> 80
            else -> 100
        }
        latestOnLoadStateChanged(loadState, pct)
    }

    // Timeout safety if IFrame API never initializes on a poor connection
    LaunchedEffect(youtubeId, isPlayerReady, embedError) {
        if (!isPlayerReady && embedError == null) {
            delay(15_000L)
            if (!isPlayerReady && embedError == null) {
                embedError = "Taking too long to fetch this video. Check your internet connection and tap Retry."
            }
        }
    }

    // Seamlessly load new video when switching Next / Previous / Up Next
    LaunchedEffect(youtubeId, isPlayerReady) {
        if (isPlayerReady && controller.player != null && lastLoadedId != youtubeId) {
            embedError = null
            knownDurationSec = 0f
            loadState = YouTubePlayerLoadState.LOADING
            lastLoadedId = youtubeId
            controller.player?.loadVideo(youtubeId, startSeconds.toFloat().coerceAtLeast(0f))
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.player = null
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        androidx.compose.runtime.key(retryGeneration) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                YouTubePlayerView(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    enableAutomaticInitialization = false
                    lifecycleOwner.lifecycle.addObserver(this)

                    // Hide external YouTube chrome so kids use KiddoFlix's safe scrub & skip controls
                    val options = IFramePlayerOptions.Builder(context)
                        .controls(0)
                        .rel(0)
                        .ivLoadPolicy(3)
                        .autoplay(1)
                        .build()

                    initialize(
                        object : AbstractYouTubePlayerListener() {
                            override fun onReady(youTubePlayer: YouTubePlayer) {
                                controller.player = youTubePlayer
                                isPlayerReady = true
                                embedError = null
                                loadState = YouTubePlayerLoadState.LOADING
                                val id = latestYoutubeId
                                lastLoadedId = id
                                youTubePlayer.loadVideo(id, latestStartSeconds.toFloat().coerceAtLeast(0f))
                            }

                            override fun onStateChange(
                                youTubePlayer: YouTubePlayer,
                                state: PlayerConstants.PlayerState
                            ) {
                                when (state) {
                                    PlayerConstants.PlayerState.UNSTARTED,
                                    PlayerConstants.PlayerState.VIDEO_CUED -> {
                                        loadState = YouTubePlayerLoadState.LOADING
                                        latestOnPlayingChanged(false)
                                    }
                                    PlayerConstants.PlayerState.BUFFERING -> {
                                        loadState = YouTubePlayerLoadState.BUFFERING
                                    }
                                    PlayerConstants.PlayerState.PLAYING -> {
                                        embedError = null
                                        loadState = YouTubePlayerLoadState.PLAYING
                                        latestOnPlayingChanged(true)
                                    }
                                    PlayerConstants.PlayerState.PAUSED -> {
                                        loadState = YouTubePlayerLoadState.PAUSED
                                        latestOnPlayingChanged(false)
                                    }
                                    PlayerConstants.PlayerState.ENDED -> {
                                        loadState = YouTubePlayerLoadState.ENDED
                                        latestOnPlayingChanged(false)
                                        latestOnEnded()
                                    }
                                    else -> Unit
                                }
                            }

                            override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                                if (second > 0.1f &&
                                    (loadState == YouTubePlayerLoadState.FETCHING ||
                                        loadState == YouTubePlayerLoadState.LOADING)
                                ) {
                                    loadState = YouTubePlayerLoadState.PLAYING
                                    latestOnPlayingChanged(true)
                                }
                                val now = System.currentTimeMillis()
                                val shouldPersist = now - lastPersistedAtMs >= 3000L
                                if (shouldPersist) {
                                    lastPersistedAtMs = now
                                }
                                latestOnPositionUpdate(
                                    (second * 1000f).toLong().coerceAtLeast(0L),
                                    (knownDurationSec * 1000f).toLong().coerceAtLeast(0L),
                                    shouldPersist
                                )
                            }

                            override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                                if (duration > 0f) {
                                    knownDurationSec = duration
                                    latestOnPositionUpdate(
                                        -1L,
                                        (duration * 1000f).toLong(),
                                        false
                                    )
                                }
                            }

                            override fun onError(
                                youTubePlayer: YouTubePlayer,
                                error: PlayerConstants.PlayerError
                            ) {
                                embedError = when (error) {
                                    PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
                                        "This YouTube video owner disabled embedded playback. Ask a parent to pick another video."
                                    PlayerConstants.PlayerError.VIDEO_NOT_FOUND ->
                                        "This video is no longer available on YouTube."
                                    PlayerConstants.PlayerError.INVALID_PARAMETER_IN_REQUEST ->
                                        "This YouTube link looks invalid. Ask a parent to check it."
                                    else ->
                                        "Could not play this YouTube video. Check your internet connection and tap Retry."
                                }
                            }
                        },
                        options
                    )
                }
            },
            onRelease = { view ->
                lifecycleOwner.lifecycle.removeObserver(view)
                controller.player = null
                view.release()
            }
        )
        }

        // Compact translucent loading/buffering pill (never permanently obscures video frames)
        AnimatedVisibility(
            visible = embedError == null && (
                loadState == YouTubePlayerLoadState.FETCHING ||
                    loadState == YouTubePlayerLoadState.LOADING ||
                    loadState == YouTubePlayerLoadState.BUFFERING
                ),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = DarkNavy.copy(alpha = 0.84f),
                border = BorderStroke(1.5.dp, WarmYellow.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = WarmYellow,
                        trackColor = PureWhite.copy(alpha = 0.2f),
                        strokeWidth = 3.5.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = when (loadState) {
                            YouTubePlayerLoadState.FETCHING -> "Fetching video…"
                            YouTubePlayerLoadState.BUFFERING -> "Buffering…"
                            else -> "Loading video…"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite
                    )
                }
            }
        }

        // Error overlay with Retry
        if (embedError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkNavy)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = "Playback issue",
                    tint = WarmYellow,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = embedError ?: "Unable to play video",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        embedError = null
                        loadState = YouTubePlayerLoadState.LOADING
                        val p = controller.player
                        if (p != null) {
                            lastLoadedId = youtubeId
                            p.loadVideo(youtubeId, startSeconds.toFloat().coerceAtLeast(0f))
                        } else {
                            isPlayerReady = false
                            lastLoadedId = null
                            loadState = YouTubePlayerLoadState.FETCHING
                            retryGeneration += 1
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SoftBlue),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Retry", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
