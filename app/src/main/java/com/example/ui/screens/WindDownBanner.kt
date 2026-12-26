package com.example.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Plays a gentle, low-volume two-tone wind-down chime on the media stream.
 * Safe no-op if audio hardware is unavailable or muted.
 */
suspend fun playGentleWindDownChime() {
    withContext(Dispatchers.IO) {
        var toneGenerator: ToneGenerator? = null
        runCatching {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 35)
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 260)
            delay(320L)
        }
        runCatching { toneGenerator?.release() }
    }
}

@Composable
fun WindDownBanner(
    visible: Boolean,
    isFinishingLastVideo: Boolean,
    remainingMinutes: Int?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isFinishingLastVideo) CoralAccent else WarmYellow
    val icon = if (isFinishingLastVideo) Icons.Rounded.Bedtime else Icons.Rounded.Timer
    val title = if (isFinishingLastVideo) {
        "Last video for today"
    } else {
        val mins = (remainingMinutes ?: 5).coerceAtLeast(1)
        "$mins ${if (mins == 1) "minute" else "minutes"} left today"
    }
    val subtitle = if (isFinishingLastVideo) {
        "Finishing this video gently before break time."
    } else {
        "Wrap up calmly — break time starts soon!"
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = DarkNavy.copy(alpha = 0.94f),
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.78f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("wind_down_banner")
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.2f)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dismiss_wind_down_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss reminder",
                            tint = PureWhite.copy(alpha = 0.82f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
