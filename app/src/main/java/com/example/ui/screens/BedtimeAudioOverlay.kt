package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BedtimeCanvas
import com.example.ui.theme.BedtimeInk
import com.example.ui.theme.BedtimeMutedInk
import com.example.ui.theme.BedtimeSurface
import com.example.ui.theme.BedtimeSurfaceHigh
import com.example.ui.theme.CoralOnDark
import com.example.ui.theme.WarmYellowOnDark
import com.example.util.formatDuration
import kotlinx.coroutines.delay

private val SleepTimerOptions = listOf(0, 15, 30, 45)

/**
 * Ultra-low-glare storybook night screen for Audio-Only Bedtime Mode.
 * - Offline/local videos play with screen-off support via KiddoFlixAudioService.
 * - YouTube videos stay dimmed in the foreground to comply with YouTube ToS.
 */
@Composable
fun BedtimeAudioOverlay(
    title: String,
    isLocalVideo: Boolean,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    positionMs: Long,
    durationMs: Long,
    selectedSleepMinutes: Int,
    sleepTimerRemainingSec: Int?,
    isFadingOut: Boolean,
    onTogglePlayPause: () -> Unit,
    onRewind10: () -> Unit,
    onForward10: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSelectSleepTimer: (Int) -> Unit,
    onExitBedtimeAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bedtime_ambient")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val twinkle by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "star_twinkle"
    )

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(positionMs.toFloat()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BedtimeCanvas)
            .systemBarsPadding()
            .testTag("bedtime_audio_overlay")
    ) {
        // Subtle calm radial backdrop (very low luminance so bedrooms stay dark)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        WarmYellowOnDark.copy(alpha = 0.06f * glowPulse),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.30f),
                    radius = size.minDimension * 0.58f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.30f),
                radius = size.minDimension * 0.58f
            )

            // Gentle twinkling stars
            val starCoords = listOf(
                0.15f to 0.14f,
                0.82f to 0.18f,
                0.24f to 0.28f,
                0.76f to 0.31f,
                0.12f to 0.44f,
                0.88f to 0.42f,
                0.34f to 0.12f,
                0.66f to 0.11f
            )
            starCoords.forEachIndexed { idx, (fx, fy) ->
                val alpha = if (idx % 2 == 0) twinkle * 0.55f else (1.1f - twinkle) * 0.45f
                drawCircle(
                    color = BedtimeInk.copy(alpha = alpha.coerceIn(0.1f, 0.55f)),
                    radius = if (idx % 3 == 0) 3.5f else 2.2f,
                    center = Offset(size.width * fx, size.height * fy)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Bedtime Audio badge + Hold-to-Exit button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BedtimeSurface,
                    border = BorderStroke(1.dp, WarmYellowOnDark.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = WarmYellowOnDark.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.bedtime_audio_mode),
                            style = MaterialTheme.typography.labelMedium,
                            color = BedtimeInk
                        )
                    }
                }

                HoldToExitBedtimePill(onExit = onExitBedtimeAudio)
            }

            Spacer(Modifier.height(24.dp))

            // Crescent moon & calm audio waves centerpiece
            Box(
                modifier = Modifier.size(184.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val moonRadius = size.minDimension * 0.28f

                    // Soft breathing halo
                    drawCircle(
                        color = WarmYellowOnDark.copy(alpha = if (isPlaying) 0.08f * glowPulse else 0.03f),
                        radius = moonRadius * (if (isPlaying) 1.55f * glowPulse else 1.32f),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = BedtimeSurfaceHigh.copy(alpha = 0.72f),
                        radius = moonRadius * 1.24f,
                        center = Offset(cx, cy)
                    )

                    // Crescent moon
                    drawCircle(
                        color = WarmYellowOnDark.copy(alpha = 0.85f),
                        radius = moonRadius,
                        center = Offset(cx - 4f, cy)
                    )
                    drawCircle(
                        color = BedtimeSurfaceHigh,
                        radius = moonRadius * 0.84f,
                        center = Offset(cx + moonRadius * 0.36f, cy - moonRadius * 0.16f)
                    )

                    // Subtle sleepy Z wave bars under moon when playing
                    if (isPlaying) {
                        val barCount = 5
                        val barSpacing = 12.dp.toPx()
                        val startX = cx - ((barCount - 1) * barSpacing) / 2f
                        val baseY = size.height * 0.88f
                        for (i in 0 until barCount) {
                            val phase = ((glowPulse - 0.85f) / 0.30f + i * 0.22f) % 1f
                            val wave = kotlin.math.sin(phase * Math.PI).toFloat().coerceAtLeast(0.2f)
                            val barH = (6.dp.toPx() + wave * 12.dp.toPx())
                            drawLine(
                                color = WarmYellowOnDark.copy(alpha = 0.45f),
                                start = Offset(startX + i * barSpacing, baseY - barH / 2f),
                                end = Offset(startX + i * barSpacing, baseY + barH / 2f),
                                strokeWidth = 3.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Tiny sparkle star beside moon
                    val sx = cx + moonRadius * 0.65f
                    val sy = cy - moonRadius * 0.45f
                    val r = 6.dp.toPx()
                    val starPath = Path().apply {
                        moveTo(sx, sy - r)
                        lineTo(sx + r * 0.28f, sy - r * 0.28f)
                        lineTo(sx + r, sy)
                        lineTo(sx + r * 0.28f, sy + r * 0.28f)
                        lineTo(sx, sy + r)
                        lineTo(sx - r * 0.28f, sy + r * 0.28f)
                        lineTo(sx - r, sy)
                        lineTo(sx - r * 0.28f, sy - r * 0.28f)
                        close()
                    }
                    drawPath(starPath, color = BedtimeInk.copy(alpha = 0.55f * twinkle + 0.15f))
                }
            }

            Spacer(Modifier.height(16.dp))

            // Track title & mode status
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = BedtimeInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Spacer(Modifier.height(8.dp))

            // Policy-compliant source guidance chip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BedtimeSurface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isLocalVideo) Icons.Rounded.Headphones else Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (isLocalVideo) WarmYellowOnDark.copy(alpha = 0.8f) else BedtimeMutedInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            if (isLocalVideo) R.string.bedtime_audio_offline_note
                            else R.string.bedtime_audio_youtube_note
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = BedtimeMutedInk,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Low-glare progress bar
            Column(modifier = Modifier.fillMaxWidth()) {
                val sliderValue = if (durationMs > 0L) {
                    val activePos = if (isScrubbing) scrubPositionMs else positionMs.toFloat()
                    (activePos / durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Slider(
                    value = sliderValue,
                    enabled = durationMs > 0L,
                    onValueChange = { fraction ->
                        isScrubbing = true
                        scrubPositionMs = fraction * durationMs
                    },
                    onValueChangeFinished = {
                        if (durationMs > 0L) {
                            onSeekTo(scrubPositionMs.toLong())
                        }
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = WarmYellowOnDark.copy(alpha = 0.8f),
                        activeTrackColor = WarmYellowOnDark.copy(alpha = 0.55f),
                        inactiveTrackColor = BedtimeSurfaceHigh,
                        disabledThumbColor = BedtimeMutedInk.copy(alpha = 0.4f),
                        disabledInactiveTrackColor = BedtimeSurfaceHigh
                    ),
                    modifier = Modifier.testTag("bedtime_audio_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(if (isScrubbing) scrubPositionMs.toLong() else positionMs).ifEmpty { "0:00" },
                        style = MaterialTheme.typography.labelSmall,
                        color = BedtimeMutedInk
                    )
                    Text(
                        text = formatDuration(durationMs).ifEmpty { "--:--" },
                        style = MaterialTheme.typography.labelSmall,
                        color = BedtimeMutedInk
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Sleepy transport controls (all >= 48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onPrevious,
                    enabled = hasPrevious,
                    shape = CircleShape,
                    color = BedtimeSurface.copy(alpha = if (hasPrevious) 1f else 0.45f),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("bedtime_prev_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = BedtimeInk.copy(alpha = if (hasPrevious) 0.88f else 0.25f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Surface(
                    onClick = onRewind10,
                    shape = CircleShape,
                    color = BedtimeSurface,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("bedtime_rewind_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = "Back 10 seconds",
                            tint = BedtimeInk.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = WarmYellowOnDark.copy(alpha = 0.22f),
                    border = BorderStroke(1.5.dp, WarmYellowOnDark.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .size(76.dp)
                        .testTag("bedtime_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = WarmYellowOnDark,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Surface(
                    onClick = onForward10,
                    shape = CircleShape,
                    color = BedtimeSurface,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("bedtime_forward_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = BedtimeInk.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Surface(
                    onClick = onNext,
                    enabled = hasNext,
                    shape = CircleShape,
                    color = BedtimeSurface.copy(alpha = if (hasNext) 1f else 0.45f),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("bedtime_next_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = BedtimeInk.copy(alpha = if (hasNext) 0.88f else 0.25f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            // Sleep Timer selector panel
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = BedtimeSurface,
                border = BorderStroke(1.dp, BedtimeSurfaceHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = WarmYellowOnDark.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.bedtime_audio_sleep_timer),
                                style = MaterialTheme.typography.titleSmall,
                                color = BedtimeInk
                            )
                        }
                        if (sleepTimerRemainingSec != null && sleepTimerRemainingSec > 0) {
                            Text(
                                text = if (isFadingOut) {
                                    stringResource(R.string.bedtime_audio_fading)
                                } else {
                                    "${formatCountdown(sleepTimerRemainingSec)} left"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isFadingOut) CoralOnDark else WarmYellowOnDark
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SleepTimerOptions.forEach { minutes ->
                            val selected = selectedSleepMinutes == minutes
                            Surface(
                                onClick = { onSelectSleepTimer(minutes) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    WarmYellowOnDark.copy(alpha = 0.2f)
                                } else {
                                    BedtimeSurfaceHigh.copy(alpha = 0.7f)
                                },
                                border = if (selected) {
                                    BorderStroke(1.dp, WarmYellowOnDark.copy(alpha = 0.6f))
                                } else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sleep_timer_${minutes}m")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (minutes == 0) "Off" else "${minutes}m",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) WarmYellowOnDark else BedtimeMutedInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldToExitBedtimePill(
    onExit: () -> Unit
) {
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (!isHolding) {
            holdProgress = 0f
            return@LaunchedEffect
        }
        val stepMs = 40L
        val totalMs = 1500L
        var elapsed = 0L
        while (isHolding && elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            holdProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        }
        if (elapsed >= totalMs) {
            onExit()
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = BedtimeSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isHolding) CoralOnDark.copy(alpha = 0.75f) else BedtimeSurfaceHigh
        ),
        modifier = Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        tryAwaitRelease()
                        isHolding = false
                    }
                )
            }
            .testTag("bedtime_exit_hold_button")
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp)) {
                if (isHolding) {
                    CircularProgressIndicator(
                        progress = { holdProgress },
                        color = CoralOnDark,
                        trackColor = BedtimeSurfaceHigh,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Return to video",
                    tint = if (isHolding) CoralOnDark else BedtimeMutedInk,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = if (isHolding) "Opening video…" else stringResource(R.string.bedtime_audio_exit_hint),
                style = MaterialTheme.typography.labelMedium,
                color = if (isHolding) CoralOnDark else BedtimeInk
            )
        }
    }
}

private fun formatCountdown(totalSeconds: Int): String {
    val mins = (totalSeconds / 60).coerceAtLeast(0)
    val secs = (totalSeconds % 60).coerceAtLeast(0)
    return "%d:%02d".format(mins, secs)
}
